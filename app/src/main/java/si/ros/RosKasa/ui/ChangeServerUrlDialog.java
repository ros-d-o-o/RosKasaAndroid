package si.ros.RosKasa.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import si.ros.RosKasa.AppPreferences;
import si.ros.RosKasa.Globals;
import si.ros.RosKasa.R;
import si.ros.RosKasa.models.MobileSetupTp;
import si.ros.RosKasa.soap.RosKasaSoapClient;

/**
 * Dvokoračni servisni dialog za spremembo URL strežnika ob neuspešnem zagonu.
 * Korak 1: zaščita z geslom ROS2024 (case-insensitive prek toUpperCase).
 * Korak 2: vnos novega URL-ja in obvezno preverjanje odzivnosti strežnika (getAppConfig)
 * pred shranjevanjem; MOBILE_ID in TOKEN ostaneta nespremenjena.
 */
public final class ChangeServerUrlDialog {

    public static final String SERVICE_PASSWORD = "ROS2024";

    public interface OnUrlVerifiedListener {
        void onUrlVerified(@NonNull String newUrl, @NonNull MobileSetupTp verifiedSetup);
    }

    private ChangeServerUrlDialog() {}

    public static boolean isServicePasswordValid(String input) {
        if (input == null) return false;
        return SERVICE_PASSWORD.equals(input.trim().toUpperCase(Locale.ROOT));
    }

    public static void show(@NonNull Context context,
                            @NonNull AppPreferences prefs,
                            @NonNull OnUrlVerifiedListener listener) {
        showPasswordStep(context, prefs, listener);
    }

    private static void showPasswordStep(@NonNull Context context,
                                         @NonNull AppPreferences prefs,
                                         @NonNull OnUrlVerifiedListener listener) {
        int pad = dp(context, 18);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, dp(context, 14), pad, dp(context, 8));
        container.setBackgroundColor(Color.parseColor("#222222"));

        TextView tvInfo = new TextView(context);
        tvInfo.setText(R.string.change_url_password_prompt);
        tvInfo.setTextColor(Color.parseColor("#DDDDDD"));
        tvInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        container.addView(tvInfo);

        EditText etPassword = new EditText(context);
        etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etPassword.setHint(R.string.change_url_password_hint);
        etPassword.setTextColor(Color.WHITE);
        etPassword.setHintTextColor(Color.parseColor("#888888"));
        etPassword.setBackgroundColor(Color.parseColor("#333333"));
        etPassword.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        etPassword.setImeOptions(EditorInfo.IME_ACTION_DONE);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = dp(context, 12);
        container.addView(etPassword, etLp);

        TextView tvError = new TextView(context);
        tvError.setTextColor(Color.parseColor("#FF6B6B"));
        tvError.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(context, 8);
        container.addView(tvError, errLp);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.change_url_password_title)
                .setView(container)
                .setPositiveButton(R.string.btn_potrdi, null)
                .setNegativeButton(R.string.btn_preklici, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnOk = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Runnable submit = () -> {
                String entered = etPassword.getText() != null ? etPassword.getText().toString() : "";
                if (isServicePasswordValid(entered)) {
                    dialog.dismiss();
                    showUrlStep(context, prefs, listener);
                } else {
                    tvError.setText(R.string.change_url_wrong_password);
                    tvError.setVisibility(View.VISIBLE);
                    etPassword.setText("");
                    etPassword.requestFocus();
                }
            };
            btnOk.setOnClickListener(v -> submit.run());
            etPassword.setOnEditorActionListener((v, actionId, event) -> {
                submit.run();
                return true;
            });
            etPassword.requestFocus();
        });

        dialog.show();
    }

    private static void showUrlStep(@NonNull Context context,
                                    @NonNull AppPreferences prefs,
                                    @NonNull OnUrlVerifiedListener listener) {
        int pad = dp(context, 18);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, dp(context, 14), pad, dp(context, 8));
        container.setBackgroundColor(Color.parseColor("#222222"));

        String mobileIdStr = prefs.getMobileId();
        TextView tvPreserved = new TextView(context);
        tvPreserved.setText(context.getString(R.string.change_url_preserved_info,
                (mobileIdStr == null || mobileIdStr.isEmpty()) ? "-" : mobileIdStr));
        tvPreserved.setTextColor(Color.parseColor("#80D8FF"));
        tvPreserved.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        container.addView(tvPreserved);

        TextView tvLabel = new TextView(context);
        tvLabel.setText(R.string.change_url_new_label);
        tvLabel.setTextColor(Color.parseColor("#CCCCCC"));
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lblLp.topMargin = dp(context, 10);
        container.addView(tvLabel, lblLp);

        EditText etUrl = new EditText(context);
        etUrl.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etUrl.setMinLines(2);
        etUrl.setMaxLines(4);
        etUrl.setGravity(Gravity.TOP | Gravity.START);
        etUrl.setText(prefs.getServerUrl());
        etUrl.setHint(R.string.hint_server_url);
        etUrl.setTextColor(Color.WHITE);
        etUrl.setHintTextColor(Color.parseColor("#888888"));
        etUrl.setBackgroundColor(Color.parseColor("#333333"));
        etUrl.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        urlLp.topMargin = dp(context, 6);
        container.addView(etUrl, urlLp);

        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setVisibility(View.GONE);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(context, 10);

        ProgressBar progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleSmall);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22));
        pbLp.rightMargin = dp(context, 8);
        statusRow.addView(progressBar, pbLp);

        TextView tvStatus = new TextView(context);
        tvStatus.setTextColor(Color.parseColor("#FFD54F"));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusRow.addView(tvStatus);
        container.addView(statusRow, stLp);

        TextView tvError = new TextView(context);
        tvError.setTextColor(Color.parseColor("#FF6B6B"));
        tvError.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(context, 8);
        container.addView(tvError, errLp);

        final ExecutorService verifyExecutor = Executors.newSingleThreadExecutor();
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        final boolean[] isChecking = {false};

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.change_url_title)
                .setView(container)
                .setPositiveButton(R.string.btn_verify_and_save, null)
                .setNegativeButton(R.string.btn_preklici, null)
                .create();

        dialog.setOnDismissListener(d -> verifyExecutor.shutdownNow());

        dialog.setOnShowListener(d -> {
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnCancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);

            btnSave.setOnClickListener(v -> {
                if (isChecking[0]) return;

                String rawUrl = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
                if (rawUrl.isEmpty()) {
                    tvError.setText(R.string.change_url_empty);
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                final String candidateUrl = RosKasaSoapClient.formatEndpoint(rawUrl);
                etUrl.setText(candidateUrl);

                if (!Globals.isNetworkAvailable(context)) {
                    tvError.setText(R.string.change_url_no_internet);
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                isChecking[0] = true;
                etUrl.setEnabled(false);
                btnSave.setEnabled(false);
                tvError.setVisibility(View.GONE);
                tvStatus.setText(R.string.change_url_verifying);
                statusRow.setVisibility(View.VISIBLE);

                int mId = 1;
                try { mId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}
                final int finalMobileId = mId;
                final String token = prefs.getToken();

                verifyExecutor.execute(() -> {
                    try {
                        MobileSetupTp setup = RosKasaSoapClient.verifyServerUrl(candidateUrl, token, finalMobileId);
                        mainHandler.post(() -> {
                            isChecking[0] = false;
                            if (!dialog.isShowing()) return;
                            prefs.updateServerUrl(candidateUrl);
                            prefs.saveMobileSetup(setup);
                            Globals.getInstance().vpisiKronologijo("Servisna sprememba URL strežnika: " + candidateUrl);
                            dialog.dismiss();
                            listener.onUrlVerified(candidateUrl, setup);
                        });
                    } catch (Exception ex) {
                        final String errDetail = RosKasaSoapClient.formatServerException(ex);
                        mainHandler.post(() -> {
                            isChecking[0] = false;
                            if (!dialog.isShowing()) return;
                            statusRow.setVisibility(View.GONE);
                            etUrl.setEnabled(true);
                            btnSave.setEnabled(true);
                            btnCancel.setEnabled(true);
                            tvError.setText(context.getString(R.string.change_url_verify_failed, errDetail));
                            tvError.setVisibility(View.VISIBLE);
                        });
                    }
                });
            });

            etUrl.requestFocus();
            if (etUrl.getText() != null) {
                etUrl.setSelection(etUrl.getText().length());
            }
        });

        dialog.show();
    }

    private static int dp(@NonNull Context context, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics());
    }
}
