package com.example.map;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;

/**
 * Part 1: Parking Search & Recommendation Screen.
 * Lets users search or switch UTAR campus destinations, filter recommendations
 * (Smart Match / Nearest / Most Spaces), inspect why a lot was recommended,
 * launch map navigation, or proceed to parking confirmation & payment.
 */
public class RecommendationActivity extends AppCompatActivity {

    public static final String EXTRA_DESTINATION = "destination";

    private static final String KEY_DESTINATION = "saved_destination";
    private static final String KEY_MODE = "saved_mode";

    private DatabaseHelper db;
    private DatabaseHelper.Destination destination;
    private ParkingRecommender.Mode currentMode = ParkingRecommender.Mode.SMART;
    private ParkingRecommender.Option currentBest;

    private AutoCompleteTextView actvSearch;
    private TextView tvDestination;
    private TextView tabSmart;
    private TextView tabNearest;
    private TextView tabMostSpaces;

    private View cardBest;
    private View boxWhy;
    private TextView tvNoParking;
    private TextView tvBestTag;
    private TextView tvBestStatus;
    private TextView tvBestName;
    private TextView tvBestDesc;
    private TextView tvBestDistance;
    private TextView tvBestSpaces;
    private ProgressBar pbBestOccupancy;
    private TextView btnChoose;
    private TextView btnNavigate;
    private TextView tvWhy;

    private TextView tvOthersTitle;
    private LinearLayout listAlternatives;
    private TextView tvFullNotice;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_recommendation);

        db = new DatabaseHelper(this);

        // Connect views
        TextView tvBack = findViewById(R.id.tvBack);
        TextView btnSearch = findViewById(R.id.btnSearch);
        actvSearch = findViewById(R.id.actvSearch);
        tvDestination = findViewById(R.id.tvDestination);

        tabSmart = findViewById(R.id.tabSmart);
        tabNearest = findViewById(R.id.tabNearest);
        tabMostSpaces = findViewById(R.id.tabMostSpaces);

        cardBest = findViewById(R.id.cardBest);
        boxWhy = findViewById(R.id.boxWhy);
        tvNoParking = findViewById(R.id.tvNoParking);
        tvBestTag = findViewById(R.id.tvBestTag);
        tvBestStatus = findViewById(R.id.tvBestStatus);
        tvBestName = findViewById(R.id.tvBestName);
        tvBestDesc = findViewById(R.id.tvBestDesc);
        tvBestDistance = findViewById(R.id.tvBestDistance);
        tvBestSpaces = findViewById(R.id.tvBestSpaces);
        pbBestOccupancy = findViewById(R.id.pbBestOccupancy);
        btnChoose = findViewById(R.id.btnChoose);
        btnNavigate = findViewById(R.id.btnNavigate);
        tvWhy = findViewById(R.id.tvWhy);

        tvOthersTitle = findViewById(R.id.tvOthersTitle);
        listAlternatives = findViewById(R.id.listAlternatives);
        tvFullNotice = findViewById(R.id.tvFullNotice);

        tvBack.setOnClickListener(v -> finish());

        // Restore saved state or read destination from Intent
        String initialName = null;
        if (savedInstanceState != null) {
            initialName = savedInstanceState.getString(KEY_DESTINATION);
            String savedMode = savedInstanceState.getString(KEY_MODE);
            if (savedMode != null) {
                try {
                    currentMode = ParkingRecommender.Mode.valueOf(savedMode);
                } catch (IllegalArgumentException ignored) {
                    currentMode = ParkingRecommender.Mode.SMART;
                }
            }
        }
        if (initialName == null) {
            initialName = getIntent().getStringExtra(EXTRA_DESTINATION);
        }

        // Load destination (fall back to the first campus block if opened directly)
        if (initialName != null) {
            destination = db.getDestination(initialName);
        }
        if (destination == null) {
            List<String> allNames = db.getDestinationNames();
            if (!allNames.isEmpty()) {
                destination = db.getDestination(allNames.get(0));
            }
        }
        if (destination == null) {
            Toast.makeText(this, "No campus destinations found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupSearchBox();

        btnSearch.setOnClickListener(v -> performSearch());

        // Mode tabs
        tabSmart.setOnClickListener(v -> setMode(ParkingRecommender.Mode.SMART));
        tabNearest.setOnClickListener(v -> setMode(ParkingRecommender.Mode.NEAREST));
        tabMostSpaces.setOnClickListener(v -> setMode(ParkingRecommender.Mode.MOST_SPACES));

        // Primary & navigation buttons
        btnChoose.setOnClickListener(v -> {
            if (currentBest != null) {
                choose(currentBest);
            }
        });

        btnNavigate.setOnClickListener(v -> {
            if (currentBest != null) {
                openMapNavigation(currentBest.lot);
            }
        });

        actvSearch.setText(destination.name, false);
        updateModeTabs();
    }

    // =================================
    // DESTINATION SEARCH
    // =================================

    private void setupSearchBox() {

        List<String> destinationNames = db.getDestinationNames();

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                destinationNames);

        actvSearch.setAdapter(adapter);
        actvSearch.setOnClickListener(v -> actvSearch.showDropDown());

        actvSearch.setOnItemClickListener((parent, view, position, id) -> performSearch());

        actvSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch();
                return true;
            }
            return false;
        });
    }

    private void performSearch() {

        String query = actvSearch.getText().toString().trim();

        if (query.isEmpty()) {
            actvSearch.setError("Please choose a destination");
            actvSearch.requestFocus();
            return;
        }

        DatabaseHelper.Destination found = db.getDestination(query);

        // Allow partial match (e.g., typing "FICT" or "Block N")
        if (found == null) {
            String lower = query.toLowerCase(Locale.ROOT);
            for (String candidate : db.getDestinationNames()) {
                if (candidate.toLowerCase(Locale.ROOT).contains(lower)) {
                    found = db.getDestination(candidate);
                    break;
                }
            }
        }

        if (found == null) {
            actvSearch.setError("Destination not found. Select from the list.");
            actvSearch.showDropDown();
            return;
        }

        actvSearch.setError(null);
        destination = found;
        actvSearch.setText(destination.name, false);

        refreshRecommendations();
    }

    // =================================
    // MODE SWITCHING
    // =================================

    private void setMode(ParkingRecommender.Mode mode) {
        currentMode = mode;
        updateModeTabs();
        refreshRecommendations();
    }

    private void updateModeTabs() {
        styleTab(tabSmart, currentMode == ParkingRecommender.Mode.SMART);
        styleTab(tabNearest, currentMode == ParkingRecommender.Mode.NEAREST);
        styleTab(tabMostSpaces, currentMode == ParkingRecommender.Mode.MOST_SPACES);
    }

    private void styleTab(TextView tab, boolean active) {
        if (active) {
            tab.setBackgroundResource(R.drawable.find_button_background);
            tab.setTextColor(Color.WHITE);
        } else {
            tab.setBackgroundResource(R.drawable.button_background);
            tab.setTextColor(Color.parseColor("#008577"));
        }
    }

    // =================================
    // SHOW RECOMMENDATIONS
    // (called in onResume so availability stays fresh after confirming a lot)
    // =================================

    @Override
    protected void onResume() {
        super.onResume();
        refreshRecommendations();
    }

    private void refreshRecommendations() {

        if (destination == null) {
            return;
        }

        tvDestination.setText("Destination: " + destination.name);

        List<DatabaseHelper.ParkingLot> lots = db.getAllLots();
        List<ParkingRecommender.Option> options = ParkingRecommender.rank(
                lots, destination.latitude, destination.longitude, currentMode);

        listAlternatives.removeAllViews();

        if (options.isEmpty()) {
            currentBest = null;
            tvNoParking.setVisibility(View.VISIBLE);
            cardBest.setVisibility(View.GONE);
            boxWhy.setVisibility(View.GONE);
            tvOthersTitle.setVisibility(View.GONE);
            tvFullNotice.setVisibility(View.GONE);
            return;
        }

        tvNoParking.setVisibility(View.GONE);
        cardBest.setVisibility(View.VISIBLE);
        boxWhy.setVisibility(View.VISIBLE);

        // Best match card
        currentBest = options.get(0);

        if (currentMode == ParkingRecommender.Mode.SMART) {
            tvBestTag.setText("Smart Match  •  " + currentBest.matchScore + "%");
        } else if (currentMode == ParkingRecommender.Mode.MOST_SPACES) {
            tvBestTag.setText("Most Spaces");
        } else {
            tvBestTag.setText("Nearest Available");
        }

        applyStatusBadge(tvBestStatus, currentBest);

        tvBestName.setText(currentBest.lot.name);
        tvBestDesc.setText(currentBest.lot.description);
        tvBestDistance.setText(currentBest.distanceText());
        tvBestSpaces.setText(currentBest.spacesText()
                + " (" + currentBest.availabilityPercent() + "% free)");

        pbBestOccupancy.setMax(Math.max(1, currentBest.lot.totalSpaces));
        pbBestOccupancy.setProgress(currentBest.lot.freeSpaces);

        // Why this spot?
        tvWhy.setText(ParkingRecommender.explain(
                lots, destination.latitude, destination.longitude,
                destination.name, currentMode));

        // Alternative available options (show up to 4)
        int alternativeCount = Math.min(options.size() - 1, 4);
        tvOthersTitle.setVisibility(alternativeCount > 0 ? View.VISIBLE : View.GONE);

        for (int i = 1; i <= alternativeCount; i++) {
            listAlternatives.addView(createAlternativeCard(options.get(i)));
        }

        // Show notice if any lots are currently full
        List<ParkingRecommender.Option> fullLots = ParkingRecommender.getFullLots(
                lots, destination.latitude, destination.longitude);

        if (!fullLots.isEmpty()) {
            StringBuilder fullText = new StringBuilder("Currently full (skipped): ");
            for (int i = 0; i < fullLots.size(); i++) {
                if (i > 0) {
                    fullText.append(", ");
                }
                fullText.append(fullLots.get(i).lot.name);
            }
            tvFullNotice.setText(fullText.toString());
            tvFullNotice.setVisibility(View.VISIBLE);
        } else {
            tvFullNotice.setVisibility(View.GONE);
        }
    }

    private LinearLayout createAlternativeCard(ParkingRecommender.Option option) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.input_background);

        int pad = dp(14);
        card.setPadding(pad, pad, pad, pad);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(10), 0, dp(10), dp(10));
        card.setLayoutParams(cardParams);

        // Top row: Lot name + Status badge
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvName = new TextView(this);
        tvName.setText(option.lot.name);
        tvName.setTextSize(18);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setTextColor(Color.parseColor("#22302D"));
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tvName.setLayoutParams(nameParams);

        TextView tvBadge = new TextView(this);
        tvBadge.setTextSize(12);
        tvBadge.setTypeface(null, Typeface.BOLD);
        applyStatusBadge(tvBadge, option);

        topRow.addView(tvName);
        topRow.addView(tvBadge);
        card.addView(topRow);

        // Lot description
        TextView tvDesc = new TextView(this);
        tvDesc.setText(option.lot.description);
        tvDesc.setTextSize(14);
        tvDesc.setTextColor(Color.parseColor("#6B7A76"));
        tvDesc.setPadding(0, dp(2), 0, dp(4));
        card.addView(tvDesc);

        // Distance & spaces line
        TextView tvMeta = new TextView(this);
        tvMeta.setText(option.distanceText() + "  |  " + option.lot.freeSpaces + " spaces free");
        tvMeta.setTextSize(14);
        tvMeta.setTypeface(null, Typeface.BOLD);
        tvMeta.setTextColor(Color.parseColor("#008577"));
        card.addView(tvMeta);

        card.setOnClickListener(v -> choose(option));

        return card;
    }

    private void applyStatusBadge(TextView badgeView, ParkingRecommender.Option option) {

        String status = option.statusLabel();
        badgeView.setText(status);
        badgeView.setTextColor(Color.WHITE);
        badgeView.setPadding(dp(10), dp(3), dp(10), dp(3));

        int color;
        if ("Full".equals(status)) {
            color = Color.parseColor("#B3261E");
        } else if ("Limited".equals(status)) {
            color = Color.parseColor("#D98200");
        } else {
            color = Color.parseColor("#008577");
        }

        GradientDrawable pill = new GradientDrawable();
        pill.setColor(color);
        pill.setCornerRadius(dp(10));
        badgeView.setBackground(pill);
    }

    // =================================
    // ACTIONS: CHOOSE LOT / NAVIGATE
    // =================================

    private void choose(ParkingRecommender.Option option) {

        Intent intent = new Intent(this, ParkingPaymentActivity.class);
        intent.putExtra(ParkingPaymentActivity.EXTRA_LOT_ID, option.lot.id);
        intent.putExtra(ParkingPaymentActivity.EXTRA_DESTINATION, destination.name);
        intent.putExtra(ParkingPaymentActivity.EXTRA_DISTANCE, option.distanceMeters);
        startActivity(intent);
    }

    private void openMapNavigation(DatabaseHelper.ParkingLot lot) {

        String label = Uri.encode("UTAR " + lot.name);
        Uri geoUri = Uri.parse(String.format(Locale.US,
                "geo:%f,%f?q=%f,%f(%s)",
                lot.latitude, lot.longitude, lot.latitude, lot.longitude, label));

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);

        if (mapIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            // Fallback to browser Google Maps link
            Uri webUri = Uri.parse(String.format(Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                    lot.latitude, lot.longitude));
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, webUri));
            } catch (Exception e) {
                Toast.makeText(this, "No map app available for navigation",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    // =================================
    // SAVE STATE / CLOSE DATABASE
    // =================================

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (destination != null) {
            outState.putString(KEY_DESTINATION, destination.name);
        }
        outState.putString(KEY_MODE, currentMode.name());
    }

    @Override
    protected void onDestroy() {
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }
}