SMARTPARK PROTOTYPE - what is inside
====================================

Open this folder in Android Studio (File > Open) and press Run. No new libraries were added.
The first run creates the SQLite database. If you change a table later, increase DB_VERSION
in DatabaseHelper.java (or uninstall the app from the phone).

FLOW
 1. LoginActivity            Log in / sign up (feature 5)   -> saved in SQLite, remembered with SharedPreferences
 2. MainActivity             Dashboard: map + search + buttons + weather (REST API)
 3. RecommendationActivity   Search and recommendation (feature 1)
 4. ParkingPaymentActivity   Parking confirmation and payment (feature 2)
        - has a permit for this semester -> confirm only, no payment
        - no permit                       -> pay per hour, then confirm
 5. PermitPaymentActivity    Buy a one-semester parking permit (feature 3)
 6. IssueReportActivity      Issue report with photo (feature 4)
 7. EventParkingActivity     Event Parking: visitors search an event by name or venue
    EventDetailActivity      shows the event venue + recommended parking on a map, then continues to
                             ParkingPaymentActivity (visitors have no permit, so they pay per hour)
 Icon (feature 6)            mipmap-* + ic_launcher_*.xml

OTHER FILES
 DatabaseHelper.java      ONE shared database: users, parking_lots, destinations, events, permits, payments, issue_reports
 SessionManager.java      who is logged in
 ParkingRecommender.java  recommendation rule (plain Java): nearest lot to the destination that still has free spaces

REAL CAMPUS DATA (from docs/Kampar_Campus_Map.pdf, March 2016 layout)
 - 11 main car parking zones: Zone A, C, D, F, G, H, I, K, L, N, P (the others were left out)
 - Destinations = Block A to P (no O): A Heritage Hall, B Learning Complex I, C Student Pavilion I,
   D FSc, E FEGT, F Administration Block, G Library, H FBF, I Lecture Complex I, J Engineering Workshop,
   K Student Pavilion II, L Lecture Complex II, M Dewan Tun Dr Ling Liong Sik, N FICT and IPSR Lab, P FAS and ICS
 - Every position is stored as a pixel position on the campus map and turned into latitude / longitude
   by CampusMap.java, using 3 control points copied from Google Maps (Dewan, Heritage Hall, Library).
   docs/zone_positions_check.png shows where each zone / building was placed on the map.
 - The numbered zones (1-12, 5A) are bicycle zones, so they are not included.
 - To change the control points: edit the GPS values in CampusMap.java, then uninstall the app
   (or increase DB_VERSION) so the data is loaded again.

SAMPLE DATA TO REPLACE (all in DatabaseHelper.java)
 - free spaces and total spaces of the parking zones
 - the sample events (names and dates; the venues are real places)
 - pay-per-use rate (HOURLY_RATE) and CURRENT_SEMESTER
 - permit prices (CAR_FEE / MOTORCYCLE_FEE in PermitPaymentActivity.java)

CHANGES TO THE ORIGINAL PROJECT
 - MainActivity: markers now come from SQLite; added search box, logout, weather, Event Parking button
 - activity_main.xml: wrapped in a ScrollView, map height 320dp
 - themes.xml / values-night: light theme + green colorPrimary (text stays readable)
 - strings.xml: app name "SmartPark"
 - AndroidManifest.xml: LoginActivity is now the launcher screen; 7 new activities registered
 - old ic_launcher*.webp deleted, new icon added
 - y.pub (SSH key file) removed from the project
