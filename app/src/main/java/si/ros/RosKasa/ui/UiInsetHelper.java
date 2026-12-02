package si.ros.RosKasa.ui;

import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import si.ros.RosKasa.Globals;

/**
 * Enotna podpora za varne zgornje/spodnje robove (statusna vrstica, navigacijska vrstica, tipkovnica,
 * display cutout) ter parameter UPOSTEVAMZGORAJSPODAJ=D (skladno z Delphi ApplyAndroidSafePadding).
 */
public final class UiInsetHelper {

    private UiInsetHelper() {}

    /**
     * Uporabi varne robove na celozaslonskem dialogu (uporabi prvi otrok android.R.id.content).
     */
    public static void applySafePadding(@Nullable Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        View content = dialog.findViewById(android.R.id.content);
        View target = content;
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            target = ((ViewGroup) content).getChildAt(0);
        }
        applySafePadding(dialog.getWindow(), target);
    }

    /**
     * Uporabi varne robove na podanem korenskem pogledu znotraj okna (Activity ali Dialog).
     */
    public static void applySafePadding(@Nullable Window window, @Nullable View rootView) {
        if (rootView == null) return;

        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false);
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.setAppearanceLightStatusBars(false);
                controller.setAppearanceLightNavigationBars(false);
            }
        }

        final int initLeft = rootView.getPaddingLeft();
        final int initTop = rootView.getPaddingTop();
        final int initRight = rootView.getPaddingRight();
        final int initBottom = rootView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());

            int top = systemBars.top;
            int bottom = Math.max(systemBars.bottom, ime.bottom);

            // Če je parameter UPOSTEVAMZGORAJSPODAJ=D ali Android 15+ (API 35+) in okno vrne 0 inset,
            // uporabimo sistemski dimenziji status_bar_height / navigation_bar_height (skladno z Delphi ApplyAndroidSafePadding).
            boolean enforceSafeBars = Globals.getInstance().isUpostevamZgorajSpodaj()
                    || Build.VERSION.SDK_INT >= 35;
            if (enforceSafeBars) {
                if (top <= 0) {
                    top = getSystemBarHeightPx(v.getContext(), "status_bar_height");
                }
                if (bottom <= 0) {
                    bottom = getSystemBarHeightPx(v.getContext(), "navigation_bar_height");
                }
            }

            v.setPadding(
                    initLeft + systemBars.left,
                    initTop + top,
                    initRight + systemBars.right,
                    initBottom + bottom
            );
            return WindowInsetsCompat.CONSUMED;
        });

        // Takojšnji fallback za primere, ko Dialog še ni prejel prvega dispatcha insetov
        if (Globals.getInstance().isUpostevamZgorajSpodaj() || Build.VERSION.SDK_INT >= 35) {
            int fallbackTop = getSystemBarHeightPx(rootView.getContext(), "status_bar_height");
            int fallbackBottom = getSystemBarHeightPx(rootView.getContext(), "navigation_bar_height");
            rootView.setPadding(initLeft, initTop + fallbackTop, initRight, initBottom + fallbackBottom);
        }

        if (ViewCompat.isAttachedToWindow(rootView)) {
            ViewCompat.requestApplyInsets(rootView);
        } else {
            rootView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    v.removeOnAttachStateChangeListener(this);
                    ViewCompat.requestApplyInsets(v);
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {}
            });
        }
    }

    public static int getSystemBarHeightPx(@Nullable Context context, @NonNull String resourceName) {
        if (context == null) return 0;
        int resourceId = context.getResources().getIdentifier(resourceName, "dimen", "android");
        if (resourceId > 0) {
            return context.getResources().getDimensionPixelSize(resourceId);
        }
        return 0;
    }
}
