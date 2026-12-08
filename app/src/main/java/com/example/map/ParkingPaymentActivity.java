package com.example.map;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

/**
 * Opens after the user chooses a parking lot on the recommendation screen.
 *  - Student WITH a permit    -> just confirm the parking (no payment).
 *  - Student WITHOUT a permit -> pay for the parking time, then confirm.
 */
public class ParkingPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_LOT_ID = "lot_id";
    public static final String EXTRA_DESTINATION = "destination";
    public static final String EXTRA_DISTANCE = "distance";

    private DatabaseHelper db;

    private DatabaseHelper.ParkingLot lot;
    private DatabaseHelper.Permit permit;     // null if the user has no permit
    private String destinationName;
    private double distanceMeters;
    private long userId;

    private RadioGroup rgHours;
    private RadioGroup rgPayment;
    private EditText etPlate;
    private TextView tvFee;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // 1. Load XML
        setContentView(R.layout.activity_parking_payment);

        // 2. Open the database and read the data sent from the previous screen
        db = new DatabaseHelper(this);

        userId = new SessionManager(this).getUserId();

        long lotId = getIntent().getLongExtra(EXTRA_LOT_ID, -1);
        destinationName = getIntent().getStringExtra(EXTRA_DESTINATION);
        distanceMeters = getIntent().getDoubleExtra(EXTRA_DISTANCE, 0);

        lot = db.getLot(lotId);

        if (lot == null) {
            Toast.makeText(this, "Parking not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        permit = db.getPermit(userId, DatabaseHelper.CURRENT_SEMESTER);

        // 3. Connect views
        TextView tvBack = findViewById(R.id.tvBack);
        TextView tvLotName = findViewById(R.id.tvLotName);
        TextView tvLotInfo = findViewById(R.id.tvLotInfo);
        TextView tvLotSpaces = findViewById(R.id.tvLotSpaces);
        TextView tvPermitBox = findViewById(R.id.tvPermitBox);
        TextView btnConfirm = findViewById(R.id.btnConfirm);
        View layoutPayment = findViewById(R.id.layoutPayment);
        View layoutFee = findViewById(R.id.layoutFee);

        rgHours = findViewById(R.id.rgHours);
        rgPayment = findViewById(R.id.rgPayment);
        etPlate = findViewById(R.id.etPlate);
        tvFee = findViewById(R.id.tvFee);

        // 4. Parking lot summary
        tvLotName.setText(lot.name);
        tvLotInfo.setText(Math.round(distanceMeters) + " m walk to " + destinationName);
        tvLotSpaces.setText(lot.freeSpaces + " of " + lot.totalSpaces + " spaces available");

        tvBack.setOnClickListener(v -> finish());

        // 5. Permit holder or pay-per-use?
        if (permit != null) {

            // Has a permit: no payment needed
            tvPermitBox.setText("Permit active (" + permit.plate + ")\n"
                    + "No payment needed for this parking.");
            tvPermitBox.setVisibility(View.VISIBLE);

            layoutPayment.setVisibility(View.GONE);
            layoutFee.setVisibility(View.GONE);

            btnConfirm.setText("Confirm Parking");

        } else {

            // No permit: show the payment form
            rgHours.setOnCheckedChangeListener((group, checkedId) -> updateFee());
            updateFee();

            btnConfirm.setText("Pay & Confirm Parking");
        }

        btnConfirm.setOnClickListener(v -> onConfirmClicked());
    }

    // =================================
    // FEE
    // =================================

    private int getHours() {

        int checked = rgHours.getCheckedRadioButtonId();

        if (checked == R.id.rbHour2) {
            return 2;
        }

        if (checked == R.id.rbHour3) {
            return 3;
        }

        if (checked == R.id.rbHour4) {
            return 4;
        }

        return 1;
    }

    private double getFee() {

        return getHours() * DatabaseHelper.HOURLY_RATE;
    }

    private void updateFee() {

        tvFee.setText(ParkingRecommender.formatMoney(getFee()));
    }

    // =================================
    // CONFIRM
    // =================================

    private void onConfirmClicked() {

        // With a permit: confirm straight away
        if (permit != null) {
            completeParking(permit.plate, "Covered by your parking permit.");
            return;
        }

        // Without a permit: check the plate number first
        String plate = etPlate.getText().toString().trim().toUpperCase(Locale.ROOT);

        if (plate.isEmpty()) {
            etPlate.setError("Please enter your plate number");
            etPlate.requestFocus();
            return;
        }

        RadioButton selectedPayment = findViewById(rgPayment.getCheckedRadioButtonId());
        String method = selectedPayment.getText().toString();

        int hours = getHours();
        double fee = getFee();

        // Ask the user to confirm the payment
        new AlertDialog.Builder(this)
                .setTitle("Confirm payment")
                .setMessage("Pay " + ParkingRecommender.formatMoney(fee) + " for "
                        + hours + (hours == 1 ? " hour" : " hours") + " at "
                        + lot.name + " using " + method + "?")
                .setPositiveButton("Pay", (dialog, which) -> {

                    // Take a space first, so two people cannot take the last space
                    if (!reserveSpaceOrExit()) {
                        return;
                    }

                    long paymentId = db.insertPayment(userId, lot.id, plate, hours, fee, method);

                    if (paymentId == -1) {
                        Toast.makeText(this, "Could not save the payment",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    showSuccess(plate, "Paid " + ParkingRecommender.formatMoney(fee)
                            + " for " + hours + (hours == 1 ? " hour" : " hours")
                            + " using " + method + ".");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void completeParking(String plate, String paymentText) {

        if (!reserveSpaceOrExit()) {
            return;
        }

        showSuccess(plate, paymentText);
    }

    /** Takes one space from the lot. If the lot just became full, goes back. */
    private boolean reserveSpaceOrExit() {

        if (db.reserveSpace(lot.id)) {
            return true;
        }

        Toast.makeText(this, "Sorry, " + lot.name + " just became full",
                Toast.LENGTH_LONG).show();

        finish();

        return false;
    }

    private void showSuccess(String plate, String paymentText) {

        int walkMinutes = ParkingRecommender.walkMinutes(distanceMeters);

        new AlertDialog.Builder(this)
                .setTitle("Parking confirmed")
                .setMessage(lot.name + "\nVehicle: " + plate + "\n" + paymentText
                        + "\n\nWalk about " + walkMinutes + " min to " + destinationName + ".")
                .setCancelable(false)
                .setPositiveButton("Done", (dialog, which) -> {

                    // Back to the dashboard
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);

                    finish();
                })
                .show();
    }

    // =================================
    // CLOSE DATABASE
    // =================================

    @Override
    protected void onDestroy() {

        if (db != null) {
            db.close();
        }

        super.onDestroy();
    }
}
