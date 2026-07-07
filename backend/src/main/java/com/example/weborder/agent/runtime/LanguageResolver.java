package com.example.weborder.agent.runtime;

import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Response-language resolution. Priority (docs §4.1):
 * explicit preference > detected message language > UI locale >
 * session language > Accept-Language > en-US.
 */
@Component
public class LanguageResolver {

    public String resolve(String preferredLanguage, String message, String uiLocale,
                          String sessionLanguage, Locale acceptLanguage) {
        String normalized = normalize(preferredLanguage);
        if (normalized != null) {
            return normalized;
        }
        String detected = detect(message);
        if (detected != null) {
            return detected;
        }
        normalized = normalize(uiLocale);
        if (normalized != null) {
            return normalized;
        }
        normalized = normalize(sessionLanguage);
        if (normalized != null) {
            return normalized;
        }
        if (acceptLanguage != null) {
            normalized = normalize(acceptLanguage.getLanguage());
            if (normalized != null) {
                return normalized;
            }
        }
        return "en-US";
    }

    /**
     * Script-based detection: kana → ja, CJK ideographs (without kana) → zh,
     * mostly-latin text → en. Mixed text follows the dominant script.
     */
    public String detect(String message) {
        if (!StringUtils.hasText(message)) {
            return null;
        }
        int kana = 0;
        int han = 0;
        int latin = 0;
        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            if ((c >= 0x3040 && c <= 0x30FF) || (c >= 0x31F0 && c <= 0x31FF)) {
                kana++;
            } else if (c >= 0x4E00 && c <= 0x9FFF) {
                han++;
            } else if (Character.isLetter(c) && c < 0x0250) {
                latin++;
            }
        }
        if (kana > 0) {
            return "ja-JP";
        }
        if (han > 0 && han >= latin) {
            return "zh-CN";
        }
        if (latin > 0) {
            return "en-US";
        }
        return null;
    }

    /** MessageSource locale for a language tag */
    public Locale toLocale(String languageTag) {
        if (!StringUtils.hasText(languageTag)) {
            return Locale.ENGLISH;
        }
        String lang = languageTag.split("[-_]")[0].toLowerCase();
        return switch (lang) {
            case "zh" -> Locale.forLanguageTag("zh");
            case "ja" -> Locale.forLanguageTag("ja");
            default -> Locale.ENGLISH;
        };
    }

    private String normalize(String tag) {
        if (!StringUtils.hasText(tag)) {
            return null;
        }
        String lang = tag.split("[-_]")[0].toLowerCase();
        return switch (lang) {
            case "zh" -> "zh-CN";
            case "ja" -> "ja-JP";
            case "en" -> "en-US";
            default -> null;
        };
    }
}
