
package ma.tawkit.api;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HespressScraper {

    private static final String HOME_URL = "https://www.hespress.com/";

    public List<ScrapedArticle> scrapeLatest(int limit) throws Exception {
        Map<String, ScrapedArticle> articles = new LinkedHashMap<>();

        Document home = Jsoup.connect(HOME_URL)
                .userAgent("Mozilla/5.0")
                .timeout(20000)
                .get();

        Elements links = home.select("a[href]");

        for (Element link : links) {
            if (articles.size() >= limit) {
                break;
            }

            String url = link.absUrl("href");

            if (!url.matches("https?://(www\\.)?hespress\\.com/.+-\\d+\\.html.*")) {
                continue;
            }

            if (articles.containsKey(url)) {
                continue;
            }

            try {
                Document page = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0")
                        .timeout(20000)
                        .get();

                String title = getMeta(page, "og:title");
                if (title.isBlank()) {
                    Element h1 = page.selectFirst("h1");
                    title = h1 != null ? h1.text() : page.title();
                }

                String description = getMeta(page, "og:description");
                if (description.isBlank()) {
                    description = getMeta(page, "description");
                }

                String image = getMeta(page, "og:image");
                if (image.isBlank()) {
                    image = getMeta(page, "twitter:image");
                }

                String canonical = page.select("link[rel=canonical]")
                        .attr("href");

                if (!canonical.isBlank()) {
                    url = canonical;
                }

                String dateText = getMeta(page, "article:published_time");
                LocalDate publishedDate = LocalDate.now();

                if (!dateText.isBlank()) {
                    try {
                        publishedDate = java.time.OffsetDateTime
                                .parse(dateText)
                                .toLocalDate();
                    } catch (DateTimeParseException ignored) {
                        // Keep today's date if the format is different.
                    }
                }

                if (!title.isBlank()) {
                    articles.put(url, new ScrapedArticle(
                            title,
                            description,
                            image,
                            url,
                            publishedDate
                    ));
                }

                Thread.sleep(700);

            } catch (Exception e) {
                System.err.println("Article ignoré : " + url
                        + " - " + e.getMessage());
            }
        }

        return new ArrayList<>(articles.values());
    }

    private String getMeta(Document page, String property) {
        Element element = page.selectFirst(
                "meta[property=" + property + "], meta[name=" + property + "]"
        );

        return element == null ? "" : element.attr("content").trim();
    }

    public record ScrapedArticle(
            String title,
            String description,
            String imageUrl,
            String articleUrl,
            LocalDate publishedDate
    ) {}
}
