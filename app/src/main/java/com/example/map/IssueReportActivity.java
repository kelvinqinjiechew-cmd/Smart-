
package com.example.map;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class IssueReportActivity extends AppCompatActivity {

    private static final String KEY_PHOTO_PATH = "photoPath";

    private DatabaseHelper db;
    private long userId;

    private List<DatabaseHelper.ParkingLot> lots;
    private String photoPath = null;
    private String selectedIssueType = null;

    // New XML views
    private TextView tvBack;
    private Button btnSubmitReport;

    private Button btnFadedLines;
    private Button btnBrokenLight;
    private Button btnPothole;
    private Button btnBlockedSpace;
    private Button btnOther;

    private EditText etOtherProblem;
    private Spinner spinnerLocation;

    private LinearLayout photoContainer;
    private ImageView ivPhoto;
    private TextView tvPhotoText;

    // Photo picker
    private final ActivityResultLauncher<String> pickPhoto =
            registerForActivityResult(
                    new ActivityResultContracts.GetContent(),
                    uri -> {
                        if (uri != null) {
                            onPhotoPicked(uri);
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Load new XML
        setContentView(R.layout.activity_issue_report);

        // Database and logged-in user
        db = new DatabaseHelper(this);
        userId = new SessionManager(this).getUserId();

        // Connect views
        initialiseViews();

        // Back button
        tvBack.setOnClickListener(v -> finish());

        // Load parking lots into Spinner
        loadParkingLots();

        // Issue type buttons
        setupIssueTypeButtons();

        // Photo
        photoContainer.setOnClickListener(
                v -> pickPhoto.launch("image/*")
        );

        // Restore photo after screen recreation
        if (savedInstanceState != null) {
            String savedPath =
                    savedInstanceState.getString(KEY_PHOTO_PATH);

            if (savedPath != null) {
                showPhoto(savedPath);
            }
        }

        // Submit report
        btnSubmitReport.setOnClickListener(
                v -> onSubmitClicked()
        );
    }

    // =================================
    // INITIALISE VIEWS
    // =================================

    private void initialiseViews() {

        tvBack = findViewById(R.id.btnBack);
        btnSubmitReport = findViewById(R.id.btnSubmitReport);

        btnFadedLines = findViewById(R.id.btnFadedLines);
        btnBrokenLight = findViewById(R.id.btnBrokenLight);
        btnPothole = findViewById(R.id.btnPothole);
        btnBlockedSpace = findViewById(R.id.btnBlockedSpace);
        btnOther = findViewById(R.id.btnOther);

        etOtherProblem = findViewById(R.id.etOtherProblem);

        spinnerLocation = findViewById(R.id.spinnerLocation);

        photoContainer = findViewById(R.id.photoContainer);
        ivPhoto = findViewById(R.id.ivPhoto);
        tvPhotoText = findViewById(R.id.tvPhotoText);
    }

    // =================================
    // PARKING LOCATION
    // =================================

    private void loadParkingLots() {

        lots = db.getAllLots();

        List<String> lotNames = new ArrayList<>();

        for (DatabaseHelper.ParkingLot lot : lots) {
            lotNames.add(lot.name);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                lotNames
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerLocation.setAdapter(adapter);
    }

    private DatabaseHelper.ParkingLot getSelectedLot() {

        int position = spinnerLocation.getSelectedItemPosition();

        if (lots == null ||
                position < 0 ||
                position >= lots.size()) {
            return null;
        }

        return lots.get(position);
    }

    // =================================
    // ISSUE TYPE BUTTONS
    // =================================

    private void setupIssueTypeButtons() {

        btnFadedLines.setOnClickListener(
                v -> selectIssueType("Faded lines")
        );

        btnBrokenLight.setOnClickListener(
                v -> selectIssueType("Broken light")
        );

        btnPothole.setOnClickListener(
                v -> selectIssueType("Pothole")
        );

        btnBlockedSpace.setOnClickListener(
                v -> selectIssueType("Blocked space")
        );

        btnOther.setOnClickListener(
                v -> selectIssueType("Other")
        );
    }

    private void selectIssueType(String issueType) {

        selectedIssueType = issueType;

        // Reset all buttons
        Button[] buttons = {
                btnFadedLines,
                btnBrokenLight,
                btnPothole,
                btnBlockedSpace,
                btnOther
        };

        for (Button button : buttons) {

            button.setBackgroundTintList(
                    ColorStateList.valueOf(
                            Color.parseColor("#FFFFFF")
                    )
            );

            button.setTextColor(
                    Color.parseColor("#777777")
            );
        }

        // Highlight selected button
        Button selectedButton = null;

        switch (issueType) {

            case "Faded lines":
                selectedButton = btnFadedLines;
                break;

            case "Broken light":
                selectedButton = btnBrokenLight;
                break;

            case "Pothole":
                selectedButton = btnPothole;
                break;

            case "Blocked space":
                selectedButton = btnBlockedSpace;
                break;

            case "Other":
                selectedButton = btnOther;
                break;
        }

        if (selectedButton != null) {

            selectedButton.setBackgroundTintList(
                    ColorStateList.valueOf(
                            Color.parseColor("#0ABAB5")
                    )
            );

            selectedButton.setTextColor(Color.WHITE);
        }

        // Show description field only for Other
        if (issueType.equals("Other")) {

            etOtherProblem.setVisibility(View.VISIBLE);

        } else {

            etOtherProblem.setVisibility(View.GONE);
            etOtherProblem.setText("");
        }
    }

    // =================================
    // PHOTO
    // =================================

    private void onPhotoPicked(Uri uri) {

        String path = copyPhotoToAppStorage(uri);

        if (path == null) {

            Toast.makeText(
                    this,
                    "Could not load the photo",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        showPhoto(path);
    }

    private String copyPhotoToAppStorage(Uri uri) {

        File file = new File(
                getFilesDir(),
                "report_" + System.currentTimeMillis() + ".jpg"
        );

        try (
                InputStream in =
                        getContentResolver().openInputStream(uri);

                FileOutputStream out =
                        new FileOutputStream(file)
        ) {

            if (in == null) {
                return null;
            }

            byte[] buffer = new byte[8192];
            int length;

            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }

            return file.getAbsolutePath();

        } catch (IOException e) {

            return null;
        }
    }

    private void showPhoto(String path) {

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = 4;

        Bitmap bitmap =
                BitmapFactory.decodeFile(path, options);

        if (bitmap == null) {
            return;
        }

        photoPath = path;

        ivPhoto.setImageBitmap(bitmap);
        tvPhotoText.setText("Tap to change photo");
    }

    // =================================
    // SUBMIT REPORT
    // =================================

    private void onSubmitClicked() {

        // Check issue type
        if (selectedIssueType == null) {

            Toast.makeText(
                    this,
                    "Please choose an issue type",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Check parking location
        DatabaseHelper.ParkingLot lot = getSelectedLot();

        if (lot == null) {

            Toast.makeText(
                    this,
                    "Please choose a parking location",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Get description for Other
        String description = "";

        if (selectedIssueType.equals("Other")) {

            description = etOtherProblem.getText()
                    .toString()
                    .trim();

            if (description.isEmpty()) {

                etOtherProblem.setError(
                        "Please describe the problem"
                );

                return;
            }
        }

        // Save report in SQLite
        long reportId = db.insertReport(
                userId,
                lot.id,
                selectedIssueType,
                description,
                photoPath,
                lot.latitude,
                lot.longitude
        );

        if (reportId == -1) {

            Toast.makeText(
                    this,
                    "Could not save the report",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Success dialog
        new AlertDialog.Builder(this)
                .setTitle("Report submitted")
                .setMessage(
                        "Reference: R-" + reportId +
                                "\n" + selectedIssueType +
                                " at " + lot.name +
                                "\n\nThank you for helping to keep the campus safe."
                )
                .setCancelable(false)
                .setPositiveButton(
                        "OK",
                        (dialog, which) -> finish()
                )
                .show();
    }

    // =================================
    // SAVE STATE
    // =================================

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        super.onSaveInstanceState(outState);

        outState.putString(KEY_PHOTO_PATH, photoPath);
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
