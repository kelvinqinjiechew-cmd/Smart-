package com.example.map;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * ONE shared SQLite database for the whole SmartPark app.
 *
 * Tables and the screen that uses them:
 *  - users          : login / sign up
 *  - parking_lots   : dashboard map, search and recommendation, parking confirmation
 *  - destinations   : search and recommendation
 *  - events         : event parking (visitors search an event, see the venue, get a parking)
 *  - permits        : parking permit payment
 *  - payments       : parking confirmation and payment (pay-per-use)
 *  - issue_reports  : issue report
 *
 * If you change a table, increase DB_VERSION (or uninstall the app from the phone).
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "smartpark.db";
    private static final int DB_VERSION = 5;

    // Shared sample settings (change them to the real values)
    public static final String CURRENT_SEMESTER = "Oct 2026 semester";
    public static final double HOURLY_RATE = 1.00;   // RM per hour for people without a permit

    public static final String TABLE_USERS = "users";
    public static final String TABLE_LOTS = "parking_lots";
    public static final String TABLE_DESTINATIONS = "destinations";
    public static final String TABLE_EVENTS = "events";
    public static final String TABLE_PERMITS = "permits";
    public static final String TABLE_PAYMENTS = "payments";
    public static final String TABLE_REPORTS = "issue_reports";

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    // =================================
    // DATA CLASSES
    // =================================

    public static class ParkingLot {

        public final long id;
        public final String name;
        public final String description;
        public final double latitude;
        public final double longitude;
        public final int totalSpaces;
        public final int freeSpaces;

        ParkingLot(long id, String name, String description,
                   double latitude, double longitude,
                   int totalSpaces, int freeSpaces) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.latitude = latitude;
            this.longitude = longitude;
            this.totalSpaces = totalSpaces;
            this.freeSpaces = freeSpaces;
        }
    }

    public static class Destination {

        public final long id;
        public final String name;
        public final double latitude;
        public final double longitude;

        Destination(long id, String name, double latitude, double longitude) {
            this.id = id;
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public static class Event {

        public final long id;
        public final String name;
        public final String venue;
        public final String date;
        public final double latitude;
        public final double longitude;

        Event(long id, String name, String venue, String date,
              double latitude, double longitude) {
            this.id = id;
            this.name = name;
            this.venue = venue;
            this.date = date;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public static class Permit {

        public final String plate;
        public final String vehicleType;
        public final String semester;
        public final double fee;

        Permit(String plate, String vehicleType, String semester, double fee) {
            this.plate = plate;
            this.vehicleType = vehicleType;
            this.semester = semester;
            this.fee = fee;
        }
    }

    // =================================
    // CREATE TABLES
    // =================================

    @Override
    public void onCreate(SQLiteDatabase db) {

        db.execSQL("CREATE TABLE " + TABLE_USERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "student_id TEXT NOT NULL UNIQUE, "
                + "password TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_LOTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "description TEXT, "
                + "latitude REAL NOT NULL, "
                + "longitude REAL NOT NULL, "
                + "total_spaces INTEGER NOT NULL, "
                + "free_spaces INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_DESTINATIONS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "latitude REAL NOT NULL, "
                + "longitude REAL NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_EVENTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "venue TEXT NOT NULL, "
                + "event_date TEXT NOT NULL, "
                + "latitude REAL NOT NULL, "
                + "longitude REAL NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_PERMITS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL DEFAULT 0, "
                + "plate TEXT NOT NULL, "
                + "vehicle_type TEXT NOT NULL, "
                + "semester TEXT NOT NULL, "
                + "fee REAL NOT NULL, "
                + "payment_method TEXT, "
                + "paid INTEGER NOT NULL DEFAULT 0, "
                + "created_at TEXT DEFAULT CURRENT_TIMESTAMP)");

        db.execSQL("CREATE TABLE " + TABLE_PAYMENTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL DEFAULT 0, "
                + "lot_id INTEGER, "
                + "plate TEXT, "
                + "hours INTEGER, "
                + "amount REAL, "
                + "method TEXT, "
                + "paid_at TEXT DEFAULT CURRENT_TIMESTAMP)");

        db.execSQL("CREATE TABLE " + TABLE_REPORTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL DEFAULT 0, "
                + "lot_id INTEGER, "
                + "issue_type TEXT, "
                + "description TEXT, "
                + "photo_path TEXT, "
                + "latitude REAL, "
                + "longitude REAL, "
                + "reported_at TEXT DEFAULT CURRENT_TIMESTAMP)");

        seedParkingLots(db);
        seedDestinations(db);
        seedEvents(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

        // Simple approach for a student project: delete everything and start again
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_LOTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_DESTINATIONS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_EVENTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PERMITS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PAYMENTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_REPORTS);

        onCreate(db);
    }

    // =================================
    // SAMPLE DATA
    // Zones, buildings and events come from the UTAR Kampar campus map (see CampusMap.java).
    // The number of free spaces and the events are SAMPLE data.
    // =================================

    private void seedParkingLots(SQLiteDatabase db) {

        // The main car parking zones of the UTAR Kampar campus (names and positions from the campus map).
        // The number of spaces is SAMPLE data. (Zone G is full on purpose, to show the recommendation skipping it.)
        addLot(db, "Zone A", "Near Block A (Heritage Hall)", 735, 845, 60, 22);
        addLot(db, "Zone C", "Near Block B (Learning Complex I)", 893, 722, 80, 31);
        addLot(db, "Zone D", "Near Block C (Student Pavilion I)", 975, 661, 120, 48);
        addLot(db, "Zone F", "Near Block D (Faculty of Science)", 1050, 606, 90, 36);
        addLot(db, "Zone G", "Near Block E (FEGT)", 995, 458, 40, 0);
        addLot(db, "Zone H", "Near Block F (Administration Block) and Block G (Library)", 1135, 424, 30, 5);
        addLot(db, "Zone I", "Near Block I (Lecture Complex I)", 935, 190, 50, 18);
        addLot(db, "Zone K", "Near Block H (Faculty of Business and Finance)", 1050, 215, 150, 85);
        addLot(db, "Zone L", "Near Block K (Student Pavilion II) and Block L (Lecture Complex II)", 745, 170, 70, 12);
        addLot(db, "Zone N", "Near Block M (Dewan Tun Dr Ling Liong Sik)", 410, 345, 160, 95);
        addLot(db, "Zone P", "Near Block N (FICT) and Block P (FAS)", 372, 448, 200, 110);
    }

    private void addLot(SQLiteDatabase db, String name, String description,
                        int mapX, int mapY, int totalSpaces, int freeSpaces) {

        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("description", description);
        values.put("latitude", CampusMap.latitude(mapX, mapY));
        values.put("longitude", CampusMap.longitude(mapX, mapY));
        values.put("total_spaces", totalSpaces);
        values.put("free_spaces", freeSpaces);

        db.insert(TABLE_LOTS, null, values);
    }

    private void seedDestinations(SQLiteDatabase db) {

        // The campus blocks A to P (positions from the campus map)
        addDestination(db, "Block A: Heritage Hall", 800, 790);
        addDestination(db, "Block B: Learning Complex I", 810, 700);
        addDestination(db, "Block C: Student Pavilion I", 925, 625);
        addDestination(db, "Block D: Faculty of Science (FSc)", 1030, 550);
        addDestination(db, "Block E: Faculty of Engineering and Green Technology (FEGT)", 1030, 490);
        addDestination(db, "Block F: University Administration Block", 1075, 400);
        addDestination(db, "Block G: Library", 1005, 392);
        addDestination(db, "Block H: Faculty of Business and Finance (FBF)", 1010, 262);
        addDestination(db, "Block I: Lecture Complex I", 955, 300);
        addDestination(db, "Block J: Engineering Workshop", 1100, 265);
        addDestination(db, "Block K: Student Pavilion II", 830, 195);
        addDestination(db, "Block L: Lecture Complex II", 722, 208);
        addDestination(db, "Block M: Dewan Tun Dr Ling Liong Sik", 510, 345);
        addDestination(db, "Block N: Faculty of ICT (FICT) and IPSR Lab", 412, 489);
        addDestination(db, "Block P: Faculty of Arts and Social Science (FAS) and ICS", 458, 498);
    }

    // Sample events: the names and dates are SAMPLE data, the venues are campus blocks
    private void seedEvents(SQLiteDatabase db) {

        addEvent(db, "Convocation Ceremony", "Block M: Dewan Tun Dr Ling Liong Sik", "10 Dec 2026, 9:00 AM", 510, 345);
        addEvent(db, "Career Fair", "Block K: Student Pavilion II", "18 Dec 2026, 10:00 AM", 830, 195);
        addEvent(db, "Tech Talk Series", "Block N: Faculty of ICT (FICT) and IPSR Lab", "5 Jan 2027, 2:00 PM", 412, 489);
        addEvent(db, "Open Day", "Block A: Heritage Hall", "16 Jan 2027, 9:00 AM", 800, 790);
        addEvent(db, "Book Fair", "Block G: Library", "25 Jan 2027, 10:00 AM", 1005, 392);
    }

    private void addEvent(SQLiteDatabase db, String name, String venue, String date,
                          int mapX, int mapY) {

        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("venue", venue);
        values.put("event_date", date);
        values.put("latitude", CampusMap.latitude(mapX, mapY));
        values.put("longitude", CampusMap.longitude(mapX, mapY));

        db.insert(TABLE_EVENTS, null, values);
    }

    private void addDestination(SQLiteDatabase db, String name, int mapX, int mapY) {

        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("latitude", CampusMap.latitude(mapX, mapY));
        values.put("longitude", CampusMap.longitude(mapX, mapY));

        db.insert(TABLE_DESTINATIONS, null, values);
    }

    // =================================
    // USERS  (login / sign up)
    // =================================

    private static String hashPassword(String password) {

        try {

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(password.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder();

            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }

            return hex.toString();

        } catch (Exception e) {

            return password;
        }
    }

    /** Creates an account. Returns the new user id, or -1 if the student ID is already used. */
    public long registerUser(String name, String studentId, String password) {

        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("student_id", studentId);
        values.put("password", hashPassword(password));

        return getWritableDatabase().insert(TABLE_USERS, null, values);
    }

    /** Returns the user id if the student ID and password are correct, otherwise -1. */
    public long loginUser(String studentId, String password) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id FROM " + TABLE_USERS
                        + " WHERE student_id = ? AND password = ?",
                new String[]{studentId, hashPassword(password)});

        long userId = -1;

        if (cursor.moveToFirst()) {
            userId = cursor.getLong(0);
        }

        cursor.close();

        return userId;
    }

    public String getUserName(long userId) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT name FROM " + TABLE_USERS + " WHERE id = ?",
                new String[]{String.valueOf(userId)});

        String name = "";

        if (cursor.moveToFirst()) {
            name = cursor.getString(0);
        }

        cursor.close();

        return name;
    }

    // =================================
    // PARKING LOTS
    // =================================

    private static final String LOT_COLUMNS =
            "id, name, description, latitude, longitude, total_spaces, free_spaces";

    private ParkingLot readLot(Cursor cursor) {

        return new ParkingLot(
                cursor.getLong(0),
                cursor.getString(1),
                cursor.getString(2),
                cursor.getDouble(3),
                cursor.getDouble(4),
                cursor.getInt(5),
                cursor.getInt(6));
    }

    public List<ParkingLot> getAllLots() {

        List<ParkingLot> lots = new ArrayList<>();

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT " + LOT_COLUMNS + " FROM " + TABLE_LOTS + " ORDER BY name", null);

        while (cursor.moveToNext()) {
            lots.add(readLot(cursor));
        }

        cursor.close();

        return lots;
    }

    public ParkingLot getLot(long lotId) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT " + LOT_COLUMNS + " FROM " + TABLE_LOTS + " WHERE id = ?",
                new String[]{String.valueOf(lotId)});

        ParkingLot lot = null;

        if (cursor.moveToFirst()) {
            lot = readLot(cursor);
        }

        cursor.close();

        return lot;
    }

    /** Takes one free space from the lot. Returns false if the lot is already full. */
    public boolean reserveSpace(long lotId) {

        ParkingLot lot = getLot(lotId);

        if (lot == null || lot.freeSpaces <= 0) {
            return false;
        }

        ContentValues values = new ContentValues();
        values.put("free_spaces", lot.freeSpaces - 1);

        int rows = getWritableDatabase().update(
                TABLE_LOTS, values,
                "id = ? AND free_spaces > 0",
                new String[]{String.valueOf(lotId)});

        return rows > 0;
    }

    // =================================
    // DESTINATIONS  (search)
    // =================================

    public List<String> getDestinationNames() {

        List<String> names = new ArrayList<>();

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT name FROM " + TABLE_DESTINATIONS + " ORDER BY name", null);

        while (cursor.moveToNext()) {
            names.add(cursor.getString(0));
        }

        cursor.close();

        return names;
    }

    /** Finds a destination by name (not case sensitive). Returns null if there is none. */
    public Destination getDestination(String name) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, name, latitude, longitude FROM " + TABLE_DESTINATIONS
                        + " WHERE LOWER(name) = LOWER(?)",
                new String[]{name.trim()});

        Destination destination = null;

        if (cursor.moveToFirst()) {
            destination = new Destination(
                    cursor.getLong(0),
                    cursor.getString(1),
                    cursor.getDouble(2),
                    cursor.getDouble(3));
        }

        cursor.close();

        return destination;
    }

    // =================================
    // EVENTS  (event parking)
    // =================================

    private Event readEvent(Cursor cursor) {

        return new Event(
                cursor.getLong(0),
                cursor.getString(1),
                cursor.getString(2),
                cursor.getString(3),
                cursor.getDouble(4),
                cursor.getDouble(5));
    }

    /** Events whose name or venue contains the text. An empty text returns all events. */
    public List<Event> searchEvents(String text) {

        List<Event> events = new ArrayList<>();

        String like = "%" + text.trim().toLowerCase() + "%";

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, name, venue, event_date, latitude, longitude FROM " + TABLE_EVENTS
                        + " WHERE LOWER(name) LIKE ? OR LOWER(venue) LIKE ?"
                        + " ORDER BY id",
                new String[]{like, like});

        while (cursor.moveToNext()) {
            events.add(readEvent(cursor));
        }

        cursor.close();

        return events;
    }

    public Event getEvent(long eventId) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, name, venue, event_date, latitude, longitude FROM " + TABLE_EVENTS
                        + " WHERE id = ?",
                new String[]{String.valueOf(eventId)});

        Event event = null;

        if (cursor.moveToFirst()) {
            event = readEvent(cursor);
        }

        cursor.close();

        return event;
    }

    // =================================
    // PERMITS  (parking permit payment)
    // =================================

    /** Saves a paid permit. Returns the new row id, or -1 if saving failed. */
    public long insertPermit(long userId, String plate, String vehicleType,
                             String semester, double fee, String paymentMethod) {

        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("plate", plate);
        values.put("vehicle_type", vehicleType);
        values.put("semester", semester);
        values.put("fee", fee);
        values.put("payment_method", paymentMethod);
        values.put("paid", 1);

        return getWritableDatabase().insert(TABLE_PERMITS, null, values);
    }

    /** Returns the latest paid permit of this user for this semester, or null. */
    public Permit getPermit(long userId, String semester) {

        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT plate, vehicle_type, semester, fee FROM " + TABLE_PERMITS
                        + " WHERE user_id = ? AND semester = ? AND paid = 1"
                        + " ORDER BY id DESC LIMIT 1",
                new String[]{String.valueOf(userId), semester});

        Permit permit = null;

        if (cursor.moveToFirst()) {
            permit = new Permit(
                    cursor.getString(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getDouble(3));
        }

        cursor.close();

        return permit;
    }

    // =================================
    // PAYMENTS  (parking confirmation and payment)
    // =================================

    /** Saves a pay-per-use payment. Returns the new row id, or -1 if saving failed. */
    public long insertPayment(long userId, long lotId, String plate,
                              int hours, double amount, String method) {

        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("lot_id", lotId);
        values.put("plate", plate);
        values.put("hours", hours);
        values.put("amount", amount);
        values.put("method", method);

        return getWritableDatabase().insert(TABLE_PAYMENTS, null, values);
    }

    // =================================
    // ISSUE REPORTS
    // =================================

    /** Saves an issue report. Returns the new row id, or -1 if saving failed. */
    public long insertReport(long userId, long lotId, String issueType,
                             String description, String photoPath,
                             double latitude, double longitude) {

        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("lot_id", lotId);
        values.put("issue_type", issueType);
        values.put("description", description);
        values.put("photo_path", photoPath);
        values.put("latitude", latitude);
        values.put("longitude", longitude);

        return getWritableDatabase().insert(TABLE_REPORTS, null, values);
    }
}
