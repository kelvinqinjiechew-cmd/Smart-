package com.example.map;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

/**
 * Part 5: Login / Sign Up Screen.
 * Authenticates students, staff, and visitors against SQLite (SHA-256 hashed passwords)
 * and persists sessions using SessionManager. Also supports quick Guest Visitor access.
 */
public class LoginActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final String KEY_SIGN_UP_MODE = "sign_up_mode";

    private boolean signUpMode = false;
    private boolean passwordVisible = false;

    private DatabaseHelper db;
    private SessionManager session;

    private TextView tabLogin;
    private TextView tabSignUp;
    private TextView tvFormSubtitle;
    private View layoutRole;
    private RadioGroup rgRole;
    private EditText etName;
    private EditText etStudentId;
    private EditText etPassword;
    private TextView tvTogglePassword;
    private EditText etConfirmPassword;
    private TextView btnSubmit;
    private TextView btnGuest;
    private TextView tvSwitch;

    // =================================
    // ON CREATE
    // =================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // 1. Already logged in? Go straight to the dashboard
        session = new SessionManager(this);

        if (session.isLoggedIn()) {
            openDashboard();
            return;
        }

        // 2. Load XML
        setContentView(R.layout.activity_login);

        // 3. Open the database
        db = new DatabaseHelper(this);

        // 4. Connect views
        tabLogin = findViewById(R.id.tabLogin);
        tabSignUp = findViewById(R.id.tabSignUp);
        tvFormSubtitle = findViewById(R.id.tvFormSubtitle);
        layoutRole = findViewById(R.id.layoutRole);
        rgRole = findViewById(R.id.rgRole);
        etName = findViewById(R.id.etName);
        etStudentId = findViewById(R.id.etStudentId);
        etPassword = findViewById(R.id.etPassword);
        tvTogglePassword = findViewById(R.id.tvTogglePassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnGuest = findViewById(R.id.btnGuest);
        tvSwitch = findViewById(R.id.tvSwitch);

        if (savedInstanceState != null) {
            signUpMode = savedInstanceState.getBoolean(KEY_SIGN_UP_MODE, false);
        }

        // 5. Mode tabs & switch link
        tabLogin.setOnClickListener(v -> {
            signUpMode = false;
            updateMode();
        });

        tabSignUp.setOnClickListener(v -> {
            signUpMode = true;
            updateMode();
        });

        tvSwitch.setOnClickListener(v -> {
            signUpMode = !signUpMode;
            updateMode();
        });

        // 6. Role hint updates
        rgRole.setOnCheckedChangeListener((group, checkedId) -> updateIdHint());

        // 7. Show / Hide password toggle
        tvTogglePassword.setOnClickListener(v -> togglePasswordVisibility());

        // 8. Submit & keyboard Done triggers
        btnSubmit.setOnClickListener(v -> onSubmit());

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (!signUpMode && actionId == EditorInfo.IME_ACTION_DONE) {
                onSubmit();
                return true;
            }
            return false;
        });

        etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (signUpMode && actionId == EditorInfo.IME_ACTION_DONE) {
                onSubmit();
                return true;
            }
            return false;
        });

        // 9. Guest visitor mode
        btnGuest.setOnClickListener(v -> {
            session.loginAsGuest();
            Toast.makeText(this, "Continuing as campus visitor", Toast.LENGTH_SHORT).show();
            openDashboard();
        });

        updateMode();
    }

    // =================================
    // LOG IN <-> SIGN UP UI
    // =================================

    private void updateMode() {

        clearErrors();

        if (signUpMode) {
            tabSignUp.setBackgroundResource(R.drawable.find_button_background);
            tabSignUp.setTextColor(Color.WHITE);
            tabLogin.setBackgroundResource(R.drawable.button_background);
            tabLogin.setTextColor(Color.parseColor("#008577"));

            tvFormSubtitle.setText("Create a campus parking account");
            layoutRole.setVisibility(View.VISIBLE);
            etName.setVisibility(View.VISIBLE);
            etConfirmPassword.setVisibility(View.VISIBLE);
            etPassword.setImeOptions(EditorInfo.IME_ACTION_NEXT);

            btnSubmit.setText("Create Account");
            tvSwitch.setText("Already have an account? Log in");

        } else {
            tabLogin.setBackgroundResource(R.drawable.find_button_background);
            tabLogin.setTextColor(Color.WHITE);
            tabSignUp.setBackgroundResource(R.drawable.button_background);
            tabSignUp.setTextColor(Color.parseColor("#008577"));

            tvFormSubtitle.setText("Sign in to access campus parking and permits");
            layoutRole.setVisibility(View.GONE);
            etName.setVisibility(View.GONE);
            etConfirmPassword.setVisibility(View.GONE);
            etPassword.setImeOptions(EditorInfo.IME_ACTION_DONE);

            btnSubmit.setText("Log In");
            tvSwitch.setText("No account yet? Sign up");
        }

        updateIdHint();
    }

    private void updateIdHint() {
        if (!signUpMode) {
            etStudentId.setHint("Student / Staff / Visitor ID");
            return;
        }

        String role = getSelectedRole();
        if ("Staff".equals(role)) {
            etStudentId.setHint("Staff ID (e.g. ST1024)");
        } else if ("Visitor".equals(role)) {
            etStudentId.setHint("Visitor ID / Plate (e.g. V1001)");
        } else {
            etStudentId.setHint("Student ID (e.g. 2301234)");
        }
    }

    private String getSelectedRole() {
        int checked = rgRole.getCheckedRadioButtonId();
        if (checked == R.id.rbStaff) {
            return "Staff";
        }
        if (checked == R.id.rbVisitor) {
            return "Visitor";
        }
        return "Student";
    }

    private void togglePasswordVisibility() {

        passwordVisible = !passwordVisible;

        int inputType = passwordVisible
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        applyPasswordInputType(etPassword, inputType);
        applyPasswordInputType(etConfirmPassword, inputType);

        tvTogglePassword.setText(passwordVisible ? "Hide" : "Show");
    }

    private void applyPasswordInputType(EditText field, int inputType) {
        int selection = field.getSelectionEnd();
        field.setInputType(inputType);
        field.setTypeface(Typeface.DEFAULT);
        if (selection >= 0) {
            field.setSelection(Math.min(selection, field.getText().length()));
        }
    }

    private void clearErrors() {
        etName.setError(null);
        etStudentId.setError(null);
        etPassword.setError(null);
        etConfirmPassword.setError(null);
    }

    // =================================
    // SUBMIT & VALIDATION
    // =================================

    private void onSubmit() {

        clearErrors();

        String studentId = etStudentId.getText().toString()
                .trim().toUpperCase(Locale.ROOT);
        String password = etPassword.getText().toString();

        if (studentId.isEmpty()) {
            etStudentId.setError("Please enter your ID");
            etStudentId.requestFocus();
            return;
        }

        if (studentId.contains(" ")) {
            etStudentId.setError("ID should not contain spaces");
            etStudentId.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Please enter your password");
            etPassword.requestFocus();
            return;
        }

        if (signUpMode) {
            signUp(studentId, password);
        } else {
            logIn(studentId, password);
        }
    }

    private void signUp(String studentId, String password) {

        String name = etName.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString();

        if (name.length() < 2) {
            etName.setError("Please enter your full name");
            etName.requestFocus();
            return;
        }

        if (password.length() < MIN_PASSWORD_LENGTH) {
            etPassword.setError("Use at least " + MIN_PASSWORD_LENGTH + " characters");
            etPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
            return;
        }

        long userId = db.registerUser(name, studentId, password);

        if (userId == -1) {
            etStudentId.setError("This ID is already registered");
            etStudentId.requestFocus();
            return;
        }

        session.login(userId, name, getSelectedRole(), studentId);

        Toast.makeText(this, "Account created! Welcome, " + name, Toast.LENGTH_SHORT).show();

        openDashboard();
    }

    private void logIn(String studentId, String password) {

        long userId = db.loginUser(studentId, password);

        if (userId == -1) {
            etPassword.setError("Invalid ID or password");
            Toast.makeText(this, "Wrong ID or password", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = db.getUserName(userId);
        session.login(userId, name, "Student", studentId);

        openDashboard();
    }

    private void openDashboard() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    // =================================
    // SAVE STATE / CLOSE DATABASE
    // =================================

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_SIGN_UP_MODE, signUpMode);
    }

    @Override
    protected void onDestroy() {
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }
}