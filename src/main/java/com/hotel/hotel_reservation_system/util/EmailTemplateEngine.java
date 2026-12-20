package com.hotel.hotel_reservation_system.util;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal classpath HTML template renderer with HTML-escaped placeholder substitution.
 * Placeholders use the form {@code {{name}}} and user-provided values are escaped.
 */
@Component
public class EmailTemplateEngine {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-zA-Z0-9_]+)}}");

    public String render(String templateName, Map<String, String> variables) {
        String template = loadTemplate(templateName);
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder rendered = new StringBuilder(template.length());
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = variables.get(key);
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(value == null ? "" : escapeHtml(value)));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }

    private String loadTemplate(String templateName) {
        if (templateName == null || !templateName.matches("[a-z0-9-]+")) {
            throw new IllegalStateException("Invalid email template name: " + templateName);
        }
        ClassPathResource resource = new ClassPathResource("templates/email/" + templateName + ".html");
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Email template not found: " + templateName, ex);
        }
    }

    public static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&#39;");
                default -> escaped.append(c);
            }
        }
        return escaped.toString();
    }
}
