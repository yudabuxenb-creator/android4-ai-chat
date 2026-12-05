package com.example.offlinecallchat;

import java.util.LinkedHashMap;
import java.util.Map;

public class HebrewPhoneticNormalizer {

    private static final Map<String, String> FULL_SPELLING_MAP = new LinkedHashMap<String, String>();

    static {
        // המרה לכתיב מלא תקני ללא ניקוד - מונע קריאת אותיות ומספרים ב-eSpeak
        FULL_SPELLING_MAP.put("תבדוק", "תיבדוק");
        FULL_SPELLING_MAP.put("תשלח", "תישלח");
        FULL_SPELLING_MAP.put("תזכיר", "תאזכיר");
        FULL_SPELLING_MAP.put("תקבע", "תיקבע");
        FULL_SPELLING_MAP.put("תבטל", "תבטל");
        FULL_SPELLING_MAP.put("תעדכן", "תעדכן");
        FULL_SPELLING_MAP.put("תגיד", "תגיד");
        FULL_SPELLING_MAP.put("תחזור", "תחזור");
        FULL_SPELLING_MAP.put("תמשיך", "תמשיך");
        FULL_SPELLING_MAP.put("תעצור", "תעצור");
        FULL_SPELLING_MAP.put("יומן", "יומן");
        FULL_SPELLING_MAP.put("לוז", "לוז");
        FULL_SPELLING_MAP.put("מייל", "מייל");
        FULL_SPELLING_MAP.put("גימייל", "גימייל");
        FULL_SPELLING_MAP.put("וואטסאפ", "ווטסאפ");
    }

    public static String normalize(String input) {
        if (input == null) return "";

        // 1. הסרת כל סימני הניקוד (U+0591-U+05C7) וסימנים מיוחדים שגורמים לפליטת מספרים
        String cleaned = input
                .replaceAll("[\\u0591-\\u05C7]", "")
                .replace("\"", "")
                .replace("״", "")
                .replace("׳", "")
                .replace("'", "")
                .replaceAll("[^\\u05D0-\\u05EAa-zA-Z0-9\\s.,?!]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        // 2. החלפת מילים בודדות לכתיב מלא פשוט
        String[] words = cleaned.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            String punctuation = "";
            if (w.endsWith(",") || w.endsWith(".") || w.endsWith("?") || w.endsWith("!")) {
                punctuation = w.substring(w.length() - 1);
                w = w.substring(0, w.length() - 1);
            }

            String replacement = FULL_SPELLING_MAP.get(w);
            if (replacement != null) {
                sb.append(replacement);
            } else {
                sb.append(w);
            }
            sb.append(punctuation);

            if (i < words.length - 1) {
                sb.append(" ");
            }
        }

        return sb.toString().trim();
    }
}
