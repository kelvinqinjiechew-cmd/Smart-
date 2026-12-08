package com.example.map;

import android.app.AlertDialog;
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
 * Students buy a parking permit (sticker) for one semester here.
 */
public class PermitPaymentActivity extends AppCompatActivity {

    // =================================
    // SAMPLE PERMIT PRICES
    // (sample values - change them to the real permit fees)
    // =================================

    private static final double CAR_FEE = 50.00;
    private static final double MOTORCYCLE_FEE = 20.00;

    private static final String SEMESTER = DatabaseHelper.CURRENT_SEMESTER;

    private boolean isPurchased = false;

    private DatabaseHelper db;
    private long userId;

    private RadioGroup rgVehicle;
    private RadioGroup rgPayment;
    private EditText etPlate;
    private TextView tvFee;
    private TextView tvPermitStatus;
    private TextView btnBuy;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // 1. Load XML
        setContentView(R.layout.activity_permit_payment);

        // 2. Open the database and find who is logged in
        db = new DatabaseHelper(this);
        userId = new SessionManager(this).getUserId();

        // 3. Connect views
        TextView tvBack = findViewById(R.id.tvBack);
        rgVehicle = findViewById(R.id.rgVehicle);
        rgPayment = findViewById(R.id.rgPayment);
        etPlate = findViewById(R.id.etPlate);
        tvFee = findViewById(R.id.tvFee);
        tvPermitStatus = findViewById(R.id.tvPermitStatus);
        btnBuy = findViewById(R.id.btnBuy);

        // 4. Back button
        tvBack.setOnClickListener(v -> finish());

        // 5. Change the fee when the vehicle type changes
        rgVehicle.setOnCheckedChangeListener((group, checkedId) -> updateFee());
        updateFee();

        // 6. Buy button
        btnBuy.setOnClickListener(v -> onBuyClicked());

        // 7. If this student already bought a permit for this semester, show it
        DatabaseHelper.Permit permit = db.getPermit(userId, SEMESTER);

        if (permit != null) {
            showPurchasedState(permit.plate, permit.vehicleType);
        }
    }

    // =================================
    // FEE
    // =================================

    private String getVehicleType() {

        if (rgVehicle.getCheckedRadioButtonId() == R.id.rbMotorcycle) {
            return "Motorcycle";
        }

        return "Car";
    }

    private double getFee() {

        if (getVehicleType().equals("Motorcycle")) {
            return MOTORCYCLE_FEE;
        }

        return CAR_FEE;
    }

    private String getFeeText() {

        return String.format(Locale.US, "RM %.2f", getFee());
    }

    private void updateFee() {

        tvFee.setText(getFeeText());
    }

    // =================================
    // BUY PERMIT
    // =================================

    private void onBuyClicked() {

        if (isPurchased) {
            return;
        }

        // Check the plate number
        String plate = etPlate.getText().toString().trim().toUpperCase(Locale.ROOT);

        if (plate.isEmpty()) {
            etPlate.setError("Please enter your plate number");
            etPlate.requestFocus();
            return;
        }

        // Find the selected payment method
        RadioButton selectedPayment = findViewById(rgPayment.getCheckedRadioButtonId());
        String paymentMethod = selectedPayment.getText().toString();

        String vehicle = getVehicleType();
        double fee = getFee();

        // Ask the student to confirm
        new AlertDialog.Builder(this)
                .setTitle("Confirm payment")
                .setMessage("Pay " + getFeeText() + " for a " + vehicle
                        + " permit (" + plate + ") for the " + SEMESTER
                        + " using " + paymentMethod + "?")
                .setPositiveButton("Pay", (dialog, which) -> {

                    // Save the permit in SQLite
                    long id = db.insertPermit(userId, plate, vehicle, SEMESTER, fee, paymentMethod);

                    if (id == -1) {
                        Toast.makeText(this, "Could not save the permit",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    showPurchasedState(plate, vehicle);

                    Toast.makeText(this, "Permit purchased",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPurchasedState(String plate, String vehicle) {

        isPurchased = true;

        // Show the permit details in the form
        rgVehicle.check(vehicle.equals("Motorcycle") ? R.id.rbMotorcycle : R.id.rbCar);
        etPlate.setText(plate);

        // Green banner at the top
        tvPermitStatus.setText("Permit active\n" + plate + "  |  "
                + vehicle + "  |  " + SEMESTER);
        tvPermitStatus.setVisibility(View.VISIBLE);

        // Lock the form
        etPlate.setEnabled(false);
        setGroupEnabled(rgVehicle, false);
        setGroupEnabled(rgPayment, false);

        // Grey button
        btnBuy.setText("Permit Purchased");
        btnBuy.setBackgroundResource(R.drawable.pay_button_paid_background);
    }

    private void setGroupEnabled(RadioGroup group, boolean enabled) {

        for (int i = 0; i < group.getChildCount(); i++) {
            group.getChildAt(i).setEnabled(enabled);
        }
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
