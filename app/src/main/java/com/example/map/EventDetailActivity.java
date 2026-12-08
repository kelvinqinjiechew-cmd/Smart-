package com.example.map;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.maplibre.android.MapLibre;
import org.maplibre.android.WellKnownTileServer;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.List;

/**
 * Event Parking (details).
 * Shows where the event is (map) and recommends the nearest parking lot with free spaces.
 * "Choose This Parking" continues to the parking confirmation and payment screen.
 */
public class EventDetailActivity extends AppCompatActivity {

    public static final String EXTRA_EVENT_ID = "event_id";

    private static final String TAG = "MAP_DEBUG";

    // OpenFreeMap Style (same as the dashboard)
    private static final String MAP_STYLE =
            "https://tiles.openfreemap.org/styles/liberty";

    private DatabaseHelper db;
    private DatabaseHelper.Event event;

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private boolean styleReady = false;

    // The recommended parking (null if all lots are full)
    private ParkingRecommender.Option best;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // 1. Initialize MapLibre
        MapLibre.getInstance(
                getApplicationContext(),
                null,
                WellKnownTileServer.MapLibre
        );

        // 2. Load XML
        setContentView(R.layout.activity_event_detail);

        // 3. Open the database and find the event
        db = new DatabaseHelper(this);

        event = db.getEvent(getIntent().getLongExtra(EXTRA_EVENT_ID, -1));

        if (event == null) {
            Toast.makeText(this, "Event not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 4. Connect views and show the event
        TextView tvBack = findViewById(R.id.tvBack);
        TextView tvEventName = findViewById(R.id.tvEventName);
        TextView tvEventVenue = findViewById(R.id.tvEventVenue);
        TextView tvEventDate = findViewById(R.id.tvEventDate);
        mapView = findViewById(R.id.mapView);

        tvBack.setOnClickListener(v -> finish());

        tvEventName.setText(event.name);
        tvEventVenue.setText("Venue: " + event.venue);
        tvEventDate.setText(event.date);

        // 5. Map (the style is loaded only once)
        mapView.onCreate(savedInstanceState);

        mapView.getMapAsync(map -> {

            maplibreMap = map;

            map.setStyle(MAP_STYLE, style -> {

                Log.d(TAG, "EVENT MAP STYLE LOADED");

                // Fixed map (no zoom or scroll), same as the dashboard
                map.getUiSettings().setScrollGesturesEnabled(false);
                map.getUiSettings().setZoomGesturesEnabled(false);
                map.getUiSettings().setRotateGesturesEnabled(false);
                map.getUiSettings().setTiltGesturesEnabled(false);

                styleReady = true;

                drawMarkers();
            });
        });
    }

    // =================================
    // RECOMMENDED PARKING
    // (in onResume so the free spaces are fresh when coming back to this screen)
    // =================================

    private void showRecommendation() {

        View cardBest = findViewById(R.id.cardBest);
        View boxWhy = findViewById(R.id.boxWhy);
        View tvNoParking = findViewById(R.id.tvNoParking);
        TextView tvBestName = findViewById(R.id.tvBestName);
        TextView tvBestDistance = findViewById(R.id.tvBestDistance);
        TextView tvBestSpaces = findViewById(R.id.tvBestSpaces);
        TextView tvWhy = findViewById(R.id.tvWhy);
        TextView tvBackup = findViewById(R.id.tvBackup);

        List<DatabaseHelper.ParkingLot> lots = db.getAllLots();

        List<ParkingRecommender.Option> options = ParkingRecommender.rank(
                lots, event.latitude, event.longitude);

        // Nothing available
        if (options.isEmpty()) {

            best = null;

            tvNoParking.setVisibility(View.VISIBLE);
            cardBest.setVisibility(View.GONE);
            boxWhy.setVisibility(View.GONE);

            return;
        }

        tvNoParking.setVisibility(View.GONE);
        cardBest.setVisibility(View.VISIBLE);
        boxWhy.setVisibility(View.VISIBLE);

        // Best match: nearest lot to the venue with free spaces
        best = options.get(0);

        tvBestName.setText(best.lot.name);
        tvBestDistance.setText(Math.round(best.distanceMeters) + " m walk to "
                + event.venue + "  |  about " + best.walkMinutes() + " min");
        tvBestSpaces.setText(best.spacesText());

        tvWhy.setText(ParkingRecommender.explain(
                lots, event.latitude, event.longitude, event.venue));

        // Backup lot, in case the first one fills up before the visitor arrives
        if (options.size() > 1) {

            ParkingRecommender.Option backup = options.get(1);

            tvBackup.setText("Backup: " + backup.lot.name + " ("
                    + Math.round(backup.distanceMeters) + " m, "
                    + backup.lot.freeSpaces + " spaces free)");
            tvBackup.setVisibility(View.VISIBLE);

        } else {

            tvBackup.setVisibility(View.GONE);
        }

        findViewById(R.id.btnChoose).setOnClickListener(v -> choose());
    }

    private void choose() {

        if (best == null) {
            return;
        }

        Intent intent = new Intent(this, ParkingPaymentActivity.class);

        intent.putExtra(ParkingPaymentActivity.EXTRA_LOT_ID, best.lot.id);
        intent.putExtra(ParkingPaymentActivity.EXTRA_DESTINATION, event.venue);
        intent.putExtra(ParkingPaymentActivity.EXTRA_DISTANCE, best.distanceMeters);

        startActivity(intent);
    }

    // =================================
    // MAP: venue pin + recommended parking pin
    // =================================

    private void drawMarkers() {

        if (maplibreMap == null || !styleReady || event == null) {
            return;
        }

        maplibreMap.clear();

        LatLng venue = new LatLng(event.latitude, event.longitude);

        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        bounds.include(venue);

        // Pin 1: the event venue
        maplibreMap.addMarker(new MarkerOptions()
                .position(venue)
                .title(event.venue)
                .snippet("Event venue: " + event.name));

        // Pin 2: the recommended parking
        if (best != null) {

            LatLng parking = new LatLng(best.lot.latitude, best.lot.longitude);

            maplibreMap.addMarker(new MarkerOptions()
                    .position(parking)
                    .title(best.lot.name)
                    .snippet("Recommended parking"));

            bounds.include(parking);

            int padding = (int) (60 * getResources().getDisplayMetrics().density);

            mapView.post(() -> maplibreMap.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(bounds.build(), padding), 500));

        } else {

            mapView.post(() -> maplibreMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(venue, 16), 500));
        }
    }

    // =================================
    // MAP LIFECYCLE
    // =================================

    @Override
    protected void onStart() {

        super.onStart();

        if (mapView != null) {
            mapView.onStart();
        }
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (mapView != null) {
            mapView.onResume();
        }

        if (event != null) {

            showRecommendation();

            drawMarkers();
        }
    }

    @Override
    protected void onPause() {

        if (mapView != null) {
            mapView.onPause();
        }

        super.onPause();
    }

    @Override
    protected void onStop() {

        if (mapView != null) {
            mapView.onStop();
        }

        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        super.onSaveInstanceState(outState);

        if (mapView != null) {
            mapView.onSaveInstanceState(outState);
        }
    }

    @Override
    protected void onDestroy() {

        if (mapView != null) {
            mapView.onDestroy();
        }

        if (db != null) {
            db.close();
        }

        super.onDestroy();
    }

    @Override
    public void onLowMemory() {

        super.onLowMemory();

        if (mapView != null) {
            mapView.onLowMemory();
        }
    }
}
