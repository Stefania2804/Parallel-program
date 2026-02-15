import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SharedData {
    private final int nrThreads;

    private final List<Article> articles = Collections.synchronizedList(new ArrayList<>());

    private final List<String> languages = Collections.synchronizedList(new ArrayList<>());

    private final List<String> categories = Collections.synchronizedList(new ArrayList<>());

    private final List<String> linkingWords = Collections.synchronizedList(new ArrayList<>());

    private final List<Map.Entry<String, String>> categoryArticle = Collections.synchronizedList(new ArrayList<>());

    private final List<Map.Entry<String, String>> languageArticle = Collections.synchronizedList(new ArrayList<>());

    private final List<Article> uniqueArticles = Collections.synchronizedList(new ArrayList<>());

    private final ConcurrentHashMap<String, Integer> titleCount = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> uuidCount = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> interestWords = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> authorArticles = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> languageArticles = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> categoryCount = new ConcurrentHashMap<>();

    private Set<String> languagesSet = new HashSet<>();
    private Set<String> categoriesSet = new HashSet<>();
    private Set<String> linkingSet = new HashSet<>();

    private List<String> articlePaths = new ArrayList<>();
    private Path baseDir = Path.of(".");

    public SharedData(int nrThreads) {

        this.nrThreads = nrThreads;
    }

    public int getNrThreads() {
        return nrThreads;
    }

    public List<Article> getArticles() {
        return articles;
    }

    public List<String> getLanguages() {
        return languages;
    }

    public List<String> getCategories() {
        return categories;
    }

    public List<String> getLinkingWords() {
        return linkingWords;
    }

    public List<Map.Entry<String, String>> getCategoryArticle() {
        return categoryArticle;
    }

    public List<Map.Entry<String, String>> getLanguageArticle() {
        return languageArticle;
    }

    public List<Article> getUniqueArticles() {
        return uniqueArticles;
    }

    public ConcurrentHashMap<String, Integer> getTitleCount() {
        return titleCount;
    }

    public ConcurrentHashMap<String, Integer> getUuidCount() {
        return uuidCount;
    }

    public ConcurrentHashMap<String, Integer> getInterestWords() {
        return interestWords;
    }

    public ConcurrentHashMap<String, Integer> getAuthorArticles() {
        return authorArticles;
    }

    public ConcurrentHashMap<String, Integer> getLanguageArticles() {
        return languageArticles;
    }

    public ConcurrentHashMap<String, Integer> getCategoryCount() {
        return categoryCount;
    }

    public List<String> getArticlePaths() {
        return articlePaths;
    }

    public void setArticlePaths(List<String> articlePaths) {
        this.articlePaths = articlePaths;
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public void setBaseDir(Path baseDir) {
        this.baseDir = baseDir;
    }

    public Set<String> getLanguagesSet() {
        return languagesSet;
    }

    public void setLanguagesSet() {
        this.languagesSet = new HashSet<>(languages);
    }

    public Set<String> getCategoriesSet() {
        return categoriesSet;
    }

    public void setCategoriesSet() {
        this.categoriesSet = new HashSet<>(categories);
    }

    public Set<String> getLinkingSet() {
        return linkingSet;
    }

    public void setLinkingSet() {
        this.linkingSet = new HashSet<>(linkingWords);
    }


    public void buildHelperSets() {
        languagesSet = new HashSet<>(languages);
        categoriesSet = new HashSet<>(categories);
        linkingSet = new HashSet<>();
        for (String w : linkingWords) {
            if (w != null) {
                String s = w.trim().toLowerCase(Locale.ENGLISH);
                if (!s.isEmpty()) {
                    linkingSet.add(s);
                }
            }
        }
    }

    public String normalizeCategory(String category) {
        if (category == null) return "";
        return category.replace(",", "").trim().replaceAll("\\s+", "_");
    }

    public String getCategoryFile(String category) {
        return normalizeCategory(category) + ".txt";
    }

    public Set<String> getTextWords(String text) {
        String[] words = text.toLowerCase().replaceAll("[^a-z\\s]", "").replaceAll("\\s+", " ").trim().split(" ");
        return new HashSet<>(Arrays.asList(words));
    }
}
