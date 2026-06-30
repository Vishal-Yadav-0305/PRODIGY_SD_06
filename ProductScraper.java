import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

/**
 * Product Scraper (pure Java, no external libraries required)
 * ------------------------------------------------------------
 * Extracts product name, price, rating, and availability from
 * books.toscrape.com — a public sandbox site built specifically
 * for scraping practice, so there are no Terms-of-Service issues
 * running this against it.
 *
 * Uses only java.net.http.HttpClient (built into the JDK since
 * Java 11) and java.util.regex, so there is nothing to download
 * or add to a classpath: just compile and run.
 *
 * Compile: javac ProductScraper.java
 * Run:     java ProductScraper                  (scrapes all ~50 pages)
 *          java ProductScraper 5                (scrapes only first 5 pages)
 *          java ProductScraper 5 books.csv       (custom page limit + output file)
 *
 * To point this at a different site you would need to:
 *   1. Check that site's robots.txt and Terms of Service first.
 *   2. Replace the regex patterns below to match its HTML structure.
 * The overall flow (loop pages -> fetch -> parse -> write CSV) stays the same.
 */
public class ProductScraper {

    private static final String BASE_URL = "https://books.toscrape.com/catalogue/page-%d.html";
    private static final int REQUEST_DELAY_MS = 1000; // be polite to the server
    private static final Map<String, Integer> RATING_WORD_TO_NUMBER = Map.of(
            "One", 1, "Two", 2, "Three", 3, "Four", 4, "Five", 5
    );

    // Regex patterns matched against each <article class="product_pod">...</article> block
    private static final Pattern ARTICLE_PATTERN =
            Pattern.compile("<article class=\"product_pod\">(.*?)</article>", Pattern.DOTALL);
    private static final Pattern TITLE_PATTERN =
            Pattern.compile("<h3><a href=\"([^\"]+)\" title=\"([^\"]+)\"");
    private static final Pattern PRICE_PATTERN =
            Pattern.compile("<p class=\"price_color\">([^\\d]?)([\\d.]+)</p>");
    private static final Pattern RATING_PATTERN =
            Pattern.compile("star-rating (\\w+)");
    private static final Pattern AVAILABILITY_PATTERN =
            Pattern.compile("<p class=\"instock availability\">\\s*<i class=\"icon-ok\"></i>\\s*([^<]+?)\\s*</p>", Pattern.DOTALL);

    /** Simple immutable record describing one scraped product. */
    record Product(String name, String currency, double price, Integer rating,
                    String availability, String productUrl) {
    }

    public static void main(String[] args) {
        Integer maxPages = null;
        String outputPath = "products.csv";

        if (args.length >= 1) {
            try {
                maxPages = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("First argument must be a number of pages, e.g. 5");
                System.exit(1);
            }
        }
        if (args.length >= 2) {
            outputPath = args[1];
        }

        List<Product> products;
        try {
            products = scrapeAllProducts(maxPages);
        } catch (IOException | InterruptedException e) {
            System.err.println("Network error while scraping: " + e.getMessage());
            return;
        }

        saveToCsv(products, outputPath);
        printSample(products);
    }

    /** Loops through catalogue pages until pages run out or maxPages is reached. */
    private static List<Product> scrapeAllProducts(Integer maxPages) throws IOException, InterruptedException {
        List<Product> allProducts = new ArrayList<>();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        int pageNumber = 1;
        while (maxPages == null || pageNumber <= maxPages) {
            System.out.println("Fetching page " + pageNumber + "...");
            String html = fetchPage(client, pageNumber);

            if (html == null) {
                System.out.println("No more pages found.");
                break;
            }

            List<Product> pageProducts = parseProducts(html);
            if (pageProducts.isEmpty()) {
                break;
            }

            allProducts.addAll(pageProducts);
            pageNumber++;
            Thread.sleep(REQUEST_DELAY_MS);
        }

        return allProducts;
    }

    /** Fetches one catalogue page's HTML. Returns null when the page doesn't exist (HTTP 404). */
    private static String fetchPage(HttpClient client, int pageNumber) throws IOException, InterruptedException {
        String url = String.format(BASE_URL, pageNumber);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0 (educational product-scraper demo)")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (response.statusCode() == 404) {
            return null;
        }
        if (response.statusCode() != 200) {
            throw new IOException("Unexpected HTTP status " + response.statusCode() + " for " + url);
        }
        return response.body();
    }

    /** Parses one page's HTML into a list of Product records using regex extraction. */
    private static List<Product> parseProducts(String html) {
        List<Product> products = new ArrayList<>();
        Matcher articleMatcher = ARTICLE_PATTERN.matcher(html);

        while (articleMatcher.find()) {
            String block = articleMatcher.group(1);

            Matcher titleMatcher = TITLE_PATTERN.matcher(block);
            if (!titleMatcher.find()) continue; // skip malformed blocks defensively
            String relativeUrl = titleMatcher.group(1);
            String name = titleMatcher.group(2);

            Matcher priceMatcher = PRICE_PATTERN.matcher(block);
            String currency = "£";
            double price = 0.0;
            if (priceMatcher.find()) {
                if (!priceMatcher.group(1).isEmpty()) currency = priceMatcher.group(1);
                price = Double.parseDouble(priceMatcher.group(2));
            }

            Matcher ratingMatcher = RATING_PATTERN.matcher(block);
            Integer rating = ratingMatcher.find() ? RATING_WORD_TO_NUMBER.get(ratingMatcher.group(1)) : null;

            Matcher availMatcher = AVAILABILITY_PATTERN.matcher(block);
            String availability = availMatcher.find() ? availMatcher.group(1).trim() : "Unknown";

            String productUrl = "https://books.toscrape.com/catalogue/" + relativeUrl.replace("../../../", "");

            products.add(new Product(name, currency, price, rating, availability, productUrl));
        }

        return products;
    }

    /** Writes the scraped products to a CSV file, escaping quotes/commas per RFC 4180. */
    private static void saveToCsv(List<Product> products, String outputPath) {
        if (products.isEmpty()) {
            System.out.println("No products to save.");
            return;
        }

        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(outputPath), StandardCharsets.UTF_8))) {

            writer.println("name,price,currency,rating,availability,product_url");
            for (Product p : products) {
                writer.println(String.join(",",
                        csvEscape(p.name()),
                        String.valueOf(p.price()),
                        csvEscape(p.currency()),
                        p.rating() == null ? "" : String.valueOf(p.rating()),
                        csvEscape(p.availability()),
                        csvEscape(p.productUrl())
                ));
            }

            System.out.println("Saved " + products.size() + " products to " + outputPath);
        } catch (IOException e) {
            System.err.println("Failed to write CSV: " + e.getMessage());
        }
    }

    /** Wraps a field in quotes and escapes embedded quotes, only if needed (RFC 4180 style). */
    private static String csvEscape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static void printSample(List<Product> products) {
        if (products.isEmpty()) return;
        System.out.println("\nSample of scraped data:");
        products.stream().limit(5).forEach(p ->
                System.out.printf("  %-40s %s%-8.2f rating=%s (%s)%n",
                        p.name().length() > 40 ? p.name().substring(0, 40) : p.name(),
                        p.currency(), p.price(),
                        p.rating() == null ? "?" : p.rating(),
                        p.availability())
        );
    }
}