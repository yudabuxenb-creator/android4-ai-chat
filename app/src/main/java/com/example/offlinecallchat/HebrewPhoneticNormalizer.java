package com.example.offlinecallchat;

import java.util.LinkedHashMap;
import java.util.Map;

public class HebrewPhoneticNormalizer {

    private static final Map<String, String> WORD_MAP = new LinkedHashMap<String, String>();

    static {
        // ברכות ומילות קישור נפוצות
        WORD_MAP.put("שלום", "שָׁלוֹם");
        WORD_MAP.put("היי", "הַיי");
        WORD_MAP.put("בוקר טוב", "בּוֹקֶר טוֹב");
        WORD_MAP.put("ערב טוב", "עֶרֶב טוֹב");
        WORD_MAP.put("תודה", "תּוֹדָה");
        WORD_MAP.put("תודה רבה", "תּוֹדָה רַבָּה");
        WORD_MAP.put("בבקשה", "בְּבַקָּשָׁה");
        WORD_MAP.put("סליחה", "סְלִיחָה");
        WORD_MAP.put("כן", "כֵּן");
        WORD_MAP.put("לא", "לֹא");
        WORD_MAP.put("בסדר", "בְּסֵדֶר");
        WORD_MAP.put("גמור", "גָּמוּר");
        WORD_MAP.put("מעולה", "מְעוּלֶּה");
        WORD_MAP.put("אוקיי", "אוֹקֵיי");

        // פעלים ופקודות למזכירה הקולית
        WORD_MAP.put("אני", "אֲנִי");
        WORD_MAP.put("רוצה", "רוֹצֶה");
        WORD_MAP.put("צריך", "צָרִיךְ");
        WORD_MAP.put("תבדוק", "תִּבְדּוֹק");
        WORD_MAP.put("לבדוק", "לִבְדּוֹק");
        WORD_MAP.put("תשלח", "תִּשְׁלַח");
        WORD_MAP.put("לשלוח", "לִשְׁלוֹחַ");
        WORD_MAP.put("תזכיר", "תַּזְכִּיר");
        WORD_MAP.put("להזכיר", "לְהַזְכִּיר");
        WORD_MAP.put("תקבע", "תִּקְבַּע");
        WORD_MAP.put("לקבוע", "לִקְבּוֹעַ");
        WORD_MAP.put("תבטל", "תְּבַטֵּל");
        WORD_MAP.put("תעדכן", "תְּעַדְכֵּן");
        WORD_MAP.put("תגיד", "תַּגִּיד");
        WORD_MAP.put("תחזור", "תַּחֲזוֹר");
        WORD_MAP.put("תמשיך", "תַּמְשִׁיךְ");
        WORD_MAP.put("תעצור", "תַּעֲצוֹר");
        WORD_MAP.put("חכה", "חַכֵּה");
        WORD_MAP.put("רגע", "רֶגַע");
        WORD_MAP.put("שומע", "שׁוֹמֵעַ");
        WORD_MAP.put("אתה", "אַתָּה");

        // שמות עצם, זמנים ומונחים טכנולוגיים
        WORD_MAP.put("לוז", "לוּז");
        WORD_MAP.put("לו\"ז", "לוּז");
        WORD_MAP.put("יומן", "יוֹמָן");
        WORD_MAP.put("ביומן", "בַּיּוֹמָן");
        WORD_MAP.put("מייל", "מֵייל");
        WORD_MAP.put("במייל", "בַּמֵּייל");
        WORD_MAP.put("גימייל", "גִ'ימֵייל");
        WORD_MAP.put("ג'ימייל", "גִ'ימֵייל");
        WORD_MAP.put("וואטסאפ", "וָואטְסְאַפּ");
        WORD_MAP.put("הודעה", "הוֹדָעָה");
        WORD_MAP.put("פגישה", "פְּגִישָׁה");
        WORD_MAP.put("תזכורת", "תִּזְכּוֹרֶת");
        WORD_MAP.put("היום", "הַיּוֹם");
        WORD_MAP.put("מחר", "מָחָר");
        WORD_MAP.put("מחרתיים", "מָחֳרָתַיִם");
        WORD_MAP.put("אתמול", "אֶתְמוֹל");
        WORD_MAP.put("עכשיו", "עַכְשָׁיו");
        WORD_MAP.put("השעה", "הַשָּׁעָה");
        WORD_MAP.put("שעה", "שָׁעָה");
        WORD_MAP.put("בוקר", "בּוֹקֶר");
        WORD_MAP.put("צהריים", "צָהֳרַיִם");
        WORD_MAP.put("ערב", "עֶרֶב");
        WORD_MAP.put("לילה", "לַיְלָה");
        WORD_MAP.put("מה", "מָה");
        WORD_MAP.put("נשמע", "נִשְׁמָע");
        WORD_MAP.put("קורה", "קוֹרֶה");
        WORD_MAP.put("שלי", "שֶׁלִּי");
        WORD_MAP.put("שלך", "שֶׁלְּךָ");
        WORD_MAP.put("ירושלים", "יְרוּשָׁלַיִם");
        WORD_MAP.put("מורשת", "מוֹרֶשֶׁת");
        WORD_MAP.put("אברהם", "אַבְרָהָם");
        WORD_MAP.put("יהודה", "יְהוּדָה");
    }

    public static String normalize(String input) {
        if (input == null) return "";

        // 1. ניקוי תווים מיוחדים שגורמים ל-eSpeak לפלוט מספרים או שמות סימנים
        String cleaned = input
                .replace("\"", "")
                .replace("״", "")
                .replace("׳", "'")
                .replaceAll("[\\(\\)\\[\\]\\{\\}<>\\*\\#\\@\\$%^&~`_=+|\\\\/]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        // 2. החלפת ביטויים ומילים שלמות לכתיב מנוקד מדויק
        String[] words = cleaned.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            String punctuation = "";
            if (w.endsWith(",") || w.endsWith(".") || w.endsWith("?") || w.endsWith("!")) {
                punctuation = w.substring(w.length() - 1);
                w = w.substring(0, w.length() - 1);
            }

            String replacement = WORD_MAP.get(w);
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
