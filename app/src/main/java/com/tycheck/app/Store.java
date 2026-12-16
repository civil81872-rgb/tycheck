package com.tycheck.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** 개인정보와 이번 주 QR 주소를 휴대폰 안에만 저장한다(서버 전송 없음). */
public final class Store {
    public static final String[] KEYS   = {"name", "birth", "phone", "company", "job"};
    public static final String[] LABELS = {"이름 (필수)", "생년월일 8자리 (예: 19780101)", "휴대폰 번호 (숫자만)", "소속 업체", "직종 / 공종"};

    /** QR 유효기간이 금요일 ~ 목요일 (예: 12-11 금 ~ 12-17 목) */
    private static final DayOfWeek WEEK_START = DayOfWeek.FRIDAY;

    private final SharedPreferences sp;

    public Store(Context c) {
        sp = c.getSharedPreferences("tycheck", Context.MODE_PRIVATE);
    }

    public String get(String key) { return sp.getString(key, ""); }

    public void put(String key, String v) { sp.edit().putString(key, v == null ? "" : v.trim()).apply(); }

    public boolean hasProfile() { return !get("name").isEmpty(); }

    public JSONObject profileJson() {
        JSONObject o = new JSONObject();
        try {
            for (String k : KEYS) o.put(k, get(k));
        } catch (Exception ignored) { }
        return o;
    }

    // ---- 이번 주 QR 주소 ----
    public void saveUrl(String url) {
        sp.edit().putString("url", url)
                .putLong("scanDay", LocalDate.now().toEpochDay())
                .apply();
    }

    public void clearUrl() { sp.edit().remove("url").remove("scanDay").apply(); }

    /** 이번 주(금~목)에 찍은 주소가 있으면 반환, 없으면 null */
    public String currentUrl() {
        String url = sp.getString("url", null);
        long day = sp.getLong("scanDay", -1);
        if (url == null || day < 0) return null;
        LocalDate scanned = LocalDate.ofEpochDay(day);
        return weekStart(scanned).equals(weekStart(LocalDate.now())) ? url : null;
    }

    static LocalDate weekStart(LocalDate d) {
        int diff = (d.getDayOfWeek().getValue() - WEEK_START.getValue() + 7) % 7;
        return d.minusDays(diff);
    }

    /** 태영 체크 페이지 주소인지 확인 (다른 QR 오인식 방지) */
    public static boolean isValidCheckUrl(String s) {
        if (s == null) return false;
        String u = s.trim().toLowerCase();
        return u.startsWith("https://") && u.contains("taeyoung.com/") && u.contains("/staff/");
    }
}
