import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;

public class MyThread implements Runnable {

    private static final ObjectMapper mapper = new ObjectMapper();
    private final int id;
    private final int nrThreads;
    private final SharedData sharedData;
    private final CyclicBarrier barrier;

    public MyThread(SharedData sharedData, int id, CyclicBarrier barrier) {
        this.sharedData = sharedData;
        this.id = id;
        this.nrThreads = sharedData.getNrThreads();
        this.barrier = barrier;
    }

    @Override
    public void run() {
        readArticlesPhase();
        awaitBarrier();

        int n = sharedData.getArticles().size();
        int chunkSize = (n + nrThreads - 1) / nrThreads;
        int start = id * chunkSize;
        int end = Math.min(start + chunkSize, n);

        countDuplicatesPhase(start, end);
        awaitBarrier();

        if (id == 0) {
            buildUniqueArticles();
        }
        awaitBarrier();

        int m = sharedData.getUniqueArticles().size();
        int chunk2 = (m + nrThreads - 1) / nrThreads;
        int ustart = id * chunk2;
        int uend = Math.min(ustart + chunk2, m);

        processUniqueArticlesPhase(ustart, uend);
    }

    /**
     * Faza 1: citire paralela.
     * Fiecare thread citeste fisierele: id, id+P, id+2P, ...
     * Articolele sunt puse intr-o lista locala, apoi adaugate in lista globala
     * intr-un singur addAll sincronizat.
     */
    private void readArticlesPhase() {
        try {
            List<String> paths = sharedData.getArticlePaths();
            Path base = sharedData.getBaseDir();

            List<Article> localArticles = new ArrayList<>(1024);

            for (int i = id; i < paths.size(); i += nrThreads) {
                Path p = base.resolve(paths.get(i)).normalize();

                try {
                    List<Article> loaded = mapper.readValue(
                            p.toFile(),
                            new TypeReference<List<Article>>() {
                            }
                    );
                    for (Article a : loaded) {
                        if (a.getUuid() != null && a.getTitle() != null) {
                            localArticles.add(a);
                        }
                    }
                } catch (Exception e1) {
                    try {
                        Article a = mapper.readValue(p.toFile(), Article.class);
                        if (a.getUuid() != null && a.getTitle() != null) {
                            localArticles.add(a);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            synchronized (sharedData.getArticles()) {
                sharedData.getArticles().addAll(localArticles);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Faza 2: counting pentru titlu și uuid
     */
    private void countDuplicatesPhase(int start, int end) {
        List<Article> articles = sharedData.getArticles();

        for (int i = start; i < end; i++) {
            Article a = articles.get(i);
            sharedData.getTitleCount().merge(a.getTitle(), 1, Integer::sum);
            sharedData.getUuidCount().merge(a.getUuid(), 1, Integer::sum);
        }
    }

    /**
     * Faza 3: construim lista de articole unice
     * (titlu apare o singura data & uuid apare o singura data)
     */
    private void buildUniqueArticles() {
        for (Article a : sharedData.getArticles()) {
            Integer t = sharedData.getTitleCount().get(a.getTitle());
            Integer u = sharedData.getUuidCount().get(a.getUuid());

            if (t != null && t == 1 && u != null && u == 1) {
                sharedData.getUniqueArticles().add(a);
            }
        }
    }

    /**
     * Faza 4: procesam doar articolele unice:
     * - numaram articole/autor
     * - numaram articole/limba
     * - numaram categorii (norm., doar din categorii valide)
     * - construim listele category_article / language_article
     * - compute interestWords (doar EN și non-linking words)
     */
    private void processUniqueArticlesPhase(int start, int end) {
        List<Article> articles = sharedData.getUniqueArticles();
        Set<String> languagesSet = sharedData.getLanguagesSet();
        Set<String> categoriesSet = sharedData.getCategoriesSet();
        Set<String> linkingSet = sharedData.getLinkingSet();

        Set<String> localCategoryPairs = new HashSet<>();

        for (int i = start; i < end; i++) {
            Article a = articles.get(i);
            String uuid = a.getUuid();

            if (a.getAuthor() != null) {
                sharedData.getAuthorArticles().merge(a.getAuthor(), 1, Integer::sum);
            }
            if (a.getLanguage() != null) {
                sharedData.getLanguageArticles().merge(a.getLanguage(), 1, Integer::sum);
            }

            if (a.getCategories() != null) {
                boolean allValid = true;

                for (String c : a.getCategories()) {
                    if (c == null) continue;
                    String norm = sharedData.normalizeCategory(c);
                    sharedData.getCategoryCount().merge(norm, 1, Integer::sum);

                    if (!categoriesSet.contains(c.trim())) {
                        allValid = false;
                    }
                }

                if (allValid) {
                    for (String c : a.getCategories()) {
                        if (c == null) continue;
                        String file = sharedData.getCategoryFile(c);
                        String key = file + "|" + uuid;

                        if (localCategoryPairs.add(key)) {
                            sharedData.getCategoryArticle().add(new SimpleEntry<>(file, uuid));
                        }
                    }
                }
            }

            if (a.getLanguage() != null && languagesSet.contains(a.getLanguage())) {
                String file = sharedData.getCategoryFile(a.getLanguage());
                sharedData.getLanguageArticle().add(new SimpleEntry<>(file, uuid));
            }
            if (!"english".equalsIgnoreCase(a.getLanguage())) {
                continue;
            }

            Set<String> words = sharedData.getTextWords(a.getText());
            for (String w : words) {
                if (!w.isEmpty() && !linkingSet.contains(w)) {
                    sharedData.getInterestWords().merge(w, 1, Integer::sum);
                }
            }
        }
    }

    private void awaitBarrier() {
        try {
            barrier.await();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
