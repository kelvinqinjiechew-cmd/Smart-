package com.example.map;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores the active user session in SharedPreferences so users stay signed in.
 * Supports registered accounts (Student / Staff / Visitor) and Guest Visitor mode (userId = 0).
 */
public class SessionManager {

    private static final String PREFS_NAME = "smartpark_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_STUDENT_ID = "student_id";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Kept for compatibility with existing calls. */
    public void login(long userId, String name) {
        login(userId, name, "Student", "");
    }

    public void login(long userId, String name, String role, String studentId) {
        prefs.edit()
                .putLong(KEY_USER_ID, userId)
                .putString(KEY_USER_NAME, name)
                .putString(KEY_USER_ROLE, role)
                .putString(KEY_STUDENT_ID, studentId)
                .apply();
    }

    public void loginAsGuest() {
        login(0, "Visitor", "Visitor", "GUEST");
    }

    public boolean isLoggedIn() {
        return prefs.getLong(KEY_USER_ID, -1) != -1;
    }

    public boolean isGuest() {
        return prefs.getLong(KEY_USER_ID, -1) == 0;
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, -1);
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "");
    }

    public String getUserRole() {
        return prefs.getString(KEY_USER_ROLE, "Student");
    }

    public String getStudentId() {
        return prefs.getString(KEY_STUDENT_ID, "");
    }

    public void logout() {
        prefs.edit().clear().apply();
    }
}