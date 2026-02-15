import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CyclicBarrier;

public final class Tema1 {
    private Tema1() {
    }

    static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("Usage: Tema1 <nrThreads> <articlesFile> <inputFile>");
            return;
        }

        int nrThreads = Integer.parseInt(args[0]);
        String articlesFile = args[1];
        String inputFile = args[2];

        SharedData sharedData = new SharedData(nrThreads);

        readArticlesConfig(sharedData, articlesFile);
        readInputs(sharedData, inputFile);
        sharedData.buildHelperSets();

        CyclicBarrier barrier = new CyclicBarrier(nrThreads);
        Thread[] threads = new Thread[nrThreads];
        for (int i = 0; i < nrThreads; i++) {
            threads[i] = new Thread(new MyThread(sharedData, i, barrier));
            threads[i].start();
        }

        for (int i = 0; i < nrThreads; i++) {
            threads[i].join();
        }

        writeOutputs(sharedData);
    }

    private static void readArticlesConfig(SharedData sharedData, String path) throws IOException {
        File configFile = new File(path);
        Path parent = configFile.getParentFile() != null
                ? configFile.getParentFile().toPath()
                : Paths.get(".");

        sharedData.setBaseDir(parent);

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8))) {

            String line = br.readLine();
            if (line == null) return;

            int n = Integer.parseInt(line.trim());
            for (int i = 0; i < n; i++) {
                String rel = br.readLine();
                if (rel == null) break;
                rel = rel.trim();
                if (!rel.isEmpty()) {
                    sharedData.getArticlePaths().add(rel);
                }
            }
        }
    }

    private static void readInputs(SharedData sharedData, String path) throws IOException {
        File configFile = new File(path);
        File parentDir = configFile.getParentFile();

        String langPath = null;
        String catPath = null;
        String wordsPath = null;

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8))) {

            br.readLine();
            langPath = safeReadLine(br);
            catPath = safeReadLine(br);
            wordsPath = safeReadLine(br);
        }

        if (langPath != null) {
            readLinesIntoList(resolvePath(parentDir, langPath), sharedData.getLanguages(), false);
        }
        if (catPath != null) {
            readLinesIntoList(resolvePath(parentDir, catPath), sharedData.getCategories(), false);
        }
        if (wordsPath != null) {
            readLinesIntoList(resolvePath(parentDir, wordsPath), sharedData.getLinkingWords(), true);
        }
    }

    private static String safeReadLine(BufferedReader br) throws IOException {
        String line = br.readLine();
        if (line == null) return null;
        line = line.trim();
        return line.isEmpty() ? null : line;
    }

    private static File resolvePath(File parentDir, String relativePath) {
        if (parentDir == null) return new File(relativePath);
        return new File(parentDir, relativePath);
    }

    private static void readLinesIntoList(File file,
                                          List<String> target,
                                          boolean forceLowercase) throws IOException {
        if (!file.exists()) return;

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {

            String header = br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                if (forceLowercase) {
                    target.add(trimmed.toLowerCase(Locale.ENGLISH));
                } else {
                    target.add(trimmed);
                }
            }
        }
    }

    private static void writeOutputs(SharedData sd) throws IOException {
        writeAllArticles(sd);
        writeKeywords(sd);
        writeCategories(sd);
        writeLanguages(sd);
        writeReports(sd);
    }

    private static void writeKeywords(SharedData sd) throws IOException {
        List<Map.Entry<String, Integer>> list =
                new ArrayList<>(sd.getInterestWords().entrySet());

        list.sort((e1, e2) -> {
            int c1 = e1.getValue();
            int c2 = e2.getValue();
            if (c1 != c2) return Integer.compare(c2, c1);
            return e1.getKey().compareTo(e2.getKey());
        });

        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream("keywords_count.txt"), StandardCharsets.UTF_8))) {

            for (Map.Entry<String, Integer> e : list) {
                pw.println(e.getKey() + " " + e.getValue());
            }
        }
    }

    private static void writeCategories(SharedData sd) throws IOException {
        Map<String, List<String>> fileToUuids = new HashMap<>();

        for (Map.Entry<String, String> e : sd.getCategoryArticle()) {
            fileToUuids
                    .computeIfAbsent(e.getKey(), k -> new ArrayList<>())
                    .add(e.getValue());
        }

        for (Map.Entry<String, List<String>> entry : fileToUuids.entrySet()) {
            String fileName = entry.getKey();
            List<String> uuids = entry.getValue();
            Collections.sort(uuids);

            try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(fileName), StandardCharsets.UTF_8))) {

                for (String u : uuids) {
                    pw.println(u);
                }
            }
        }
    }

    private static void writeLanguages(SharedData sd) throws IOException {
        Map<String, List<String>> fileToUuids = new HashMap<>();

        for (Map.Entry<String, String> e : sd.getLanguageArticle()) {
            fileToUuids
                    .computeIfAbsent(e.getKey(), k -> new ArrayList<>())
                    .add(e.getValue());
        }

        for (Map.Entry<String, List<String>> entry : fileToUuids.entrySet()) {
            String fileName = entry.getKey();
            List<String> uuids = entry.getValue();
            Collections.sort(uuids);

            try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(fileName), StandardCharsets.UTF_8))) {

                for (String u : uuids) {
                    pw.println(u);
                }
            }
        }
    }

    private static void writeReports(SharedData sd) throws IOException {
        int totalArticles = sd.getArticles().size();
        int uniqueArticles = sd.getUniqueArticles().size();
        int duplicatesFound = totalArticles - uniqueArticles;

        String bestAuthor = "";
        int bestAuthorCount = 0;
        for (Map.Entry<String, Integer> e : sd.getAuthorArticles().entrySet()) {
            int c = e.getValue();
            if (c > bestAuthorCount ||
                    (c == bestAuthorCount && e.getKey().compareTo(bestAuthor) < 0)) {
                bestAuthor = e.getKey();
                bestAuthorCount = c;
            }
        }

        String topLang = "";
        int topLangCount = 0;
        for (Map.Entry<String, Integer> e : sd.getLanguageArticles().entrySet()) {
            int c = e.getValue();
            if (c > topLangCount ||
                    (c == topLangCount && e.getKey().compareTo(topLang) < 0)) {
                topLang = e.getKey();
                topLangCount = c;
            }
        }

        String topCat = "";
        int topCatCount = 0;
        for (Map.Entry<String, Integer> e : sd.getCategoryCount().entrySet()) {
            int c = e.getValue();
            if (c > topCatCount ||
                    (c == topCatCount && e.getKey().compareTo(topCat) < 0)) {
                topCat = e.getKey();
                topCatCount = c;
            }
        }

        Article mostRecent = null;
        for (Article a : sd.getUniqueArticles()) {
            if (mostRecent == null) {
                mostRecent = a;
            } else {
                String d1 = mostRecent.getPublished();
                String d2 = a.getPublished();
                if (d2 != null && d1 != null) {
                    int cmp = d2.compareTo(d1);
                    if (cmp > 0 || (cmp == 0 &&
                            a.getUuid().compareTo(mostRecent.getUuid()) < 0)) {
                        mostRecent = a;
                    }
                }
            }
        }

        String topKey = "";
        int topKeyCount = 0;
        for (Map.Entry<String, Integer> e : sd.getInterestWords().entrySet()) {
            int c = e.getValue();
            if (c > topKeyCount ||
                    (c == topKeyCount && e.getKey().compareTo(topKey) < 0)) {
                topKey = e.getKey();
                topKeyCount = c;
            }
        }

        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream("reports.txt"), StandardCharsets.UTF_8))) {

            pw.println("duplicates_found - " + duplicatesFound);
            pw.println("unique_articles - " + uniqueArticles);
            pw.println("best_author - " + bestAuthor + " " + bestAuthorCount);
            pw.println("top_language - " + topLang + " " + topLangCount);
            pw.println("top_category - " + topCat + " " + topCatCount);

            if (mostRecent != null) {
                pw.println("most_recent_article - " +
                        mostRecent.getPublished() + " " + mostRecent.getUrl());
            } else {
                pw.println("most_recent_article - N/A");
            }

            pw.println("top_keyword_en - " + topKey + " " + topKeyCount);
        }
    }

    private static void writeAllArticles(SharedData sd) throws IOException {
        List<Article> sorted = new ArrayList<>(sd.getUniqueArticles());

        sorted.sort((a1, a2) -> {
            String d1 = a1.getPublished();
            String d2 = a2.getPublished();

            if (d1 == null && d2 == null) {
                return a1.getUuid().compareTo(a2.getUuid());
            } else if (d1 == null) {
                return 1;
            } else if (d2 == null) {
                return -1;
            }

            int cmp = d2.compareTo(d1);
            if (cmp != 0) return cmp;

            return a1.getUuid().compareTo(a2.getUuid());
        });

        try (PrintWriter pw = new PrintWriter(
                new OutputStreamWriter(
                        new FileOutputStream("all_articles.txt"),
                        StandardCharsets.UTF_8))) {

            for (Article a : sorted) {
                pw.println(a.getUuid() + " " + a.getPublished());
            }
        }
    }

}
