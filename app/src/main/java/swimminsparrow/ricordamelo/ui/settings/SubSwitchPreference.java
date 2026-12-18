package swimminsparrow.ricordamelo.ui.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreference;

/**
 * SwitchPreference for sub-settings that visually dims its title and summary
 * when disabled, even when the app theme uses flat text colors.
 */
public class SubSwitchPreference extends SwitchPreference {

    private static final float ENABLED_ALPHA = 1.0f;
    private static final float DISABLED_ALPHA = 0.38f;

    public SubSwitchPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public SubSwitchPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public SubSwitchPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SubSwitchPreference(@NonNull Context context) {
        super(context);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        float alpha = isEnabled() ? ENABLED_ALPHA : DISABLED_ALPHA;
        View title = holder.findViewById(android.R.id.title);
        if (title != null) {
            title.setAlpha(alpha);
        }
        View summary = holder.findViewById(android.R.id.summary);
        if (summary != null) {
            summary.setAlpha(alpha);
        }
    }
}
