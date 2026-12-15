package swimminsparrow.ricordamelo.ui.common;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

import swimminsparrow.ricordamelo.R;
import swimminsparrow.ricordamelo.core.data.models.Farmaco;

/**
 * Beautiful, interactive Therapy Preview Calendar.
 * Visualizes the exact intake and pause days for any schedule pattern
 * (Every day, Specific weekdays, Interval every X days, Cycles ON/OFF).
 */
public class TherapyCalendarView extends LinearLayout {

    private ImageButton btnPrevMonth;
    private ImageButton btnNextMonth;
    private TextView tvMonthYear;
    private TextView tvMonthlyDosesSummary;
    private LinearLayout layoutCalendarWeeks;

    private final TextView[] dayCells = new TextView[42];
    private final Calendar viewCalendar = Calendar.getInstance();
    private final Calendar today = Calendar.getInstance();

    private Farmaco previewFarmaco;
    private boolean isForever = true;
    private long finishMillis = 0;

    public TherapyCalendarView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public TherapyCalendarView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public TherapyCalendarView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.view_therapy_calendar, this, true);

        btnPrevMonth = findViewById(R.id.btn_prev_month);
        btnNextMonth = findViewById(R.id.btn_next_month);
        tvMonthYear = findViewById(R.id.tv_month_year);
        tvMonthlyDosesSummary = findViewById(R.id.tv_monthly_doses_summary);
        layoutCalendarWeeks = findViewById(R.id.layout_calendar_weeks);

        setupWeekdayHeaders();
        buildDayCellsGrid(context);

        btnPrevMonth.setOnClickListener(v -> {
            viewCalendar.add(Calendar.MONTH, -1);
            rebind();
        });

        btnNextMonth.setOnClickListener(v -> {
            viewCalendar.add(Calendar.MONTH, 1);
            rebind();
        });

        rebind();
    }

    private void setupWeekdayHeaders() {
        DateFormatSymbols symbols = new DateFormatSymbols(Locale.getDefault());
        String[] shortWeekdays = symbols.getShortWeekdays(); // 1=Sun, 2=Mon, ...
        int[] headerIds = {
                R.id.tv_day_header_0,
                R.id.tv_day_header_1,
                R.id.tv_day_header_2,
                R.id.tv_day_header_3,
                R.id.tv_day_header_4,
                R.id.tv_day_header_5,
                R.id.tv_day_header_6
        };

        // Monday (2) to Sunday (1)
        int[] dayIndices = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
                Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY};

        for (int i = 0; i < 7; i++) {
            TextView tv = findViewById(headerIds[i]);
            if (tv != null && dayIndices[i] < shortWeekdays.length) {
                String dayName = shortWeekdays[dayIndices[i]];
                if (dayName != null && !dayName.isEmpty()) {
                    if (dayName.endsWith(".")) {
                        dayName = dayName.substring(0, dayName.length() - 1);
                    }
                    if (dayName.length() > 3) {
                        dayName = dayName.substring(0, 3);
                    }
                    tv.setText(dayName.toUpperCase(Locale.getDefault()));
                }
            }
        }
    }

    private void buildDayCellsGrid(Context context) {
        layoutCalendarWeeks.removeAllViews();
        int cellMarginHorizontal = dpToPx(2);
        int cellMarginVertical = dpToPx(3);
        int cellHeight = dpToPx(38);

        for (int row = 0; row < 6; row++) {
            LinearLayout weekRow = new LinearLayout(context);
            weekRow.setOrientation(LinearLayout.HORIZONTAL);
            weekRow.setWeightSum(7f);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = cellMarginVertical;
            rowParams.bottomMargin = cellMarginVertical;
            weekRow.setLayoutParams(rowParams);

            for (int col = 0; col < 7; col++) {
                TextView cell = new TextView(context);
                LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(
                        0, cellHeight, 1f);
                cellParams.leftMargin = cellMarginHorizontal;
                cellParams.rightMargin = cellMarginHorizontal;
                cell.setLayoutParams(cellParams);
                cell.setGravity(Gravity.CENTER);
                cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                weekRow.addView(cell);
                dayCells[row * 7 + col] = cell;
            }
            layoutCalendarWeeks.addView(weekRow);
        }
    }

    /**
     * Updates the displayed therapy schedule.
     */
    public void setTherapy(@Nullable Farmaco farmaco, boolean isForever, long finishMillis) {
        this.previewFarmaco = farmaco;
        this.isForever = isForever;
        this.finishMillis = finishMillis;
        rebind();
    }

    /**
     * Resets the month view to the current month or therapy start date.
     */
    public void resetToCurrentMonth() {
        viewCalendar.setTimeInMillis(System.currentTimeMillis());
        rebind();
    }

    public void rebind() {
        if (getContext() == null || tvMonthYear == null) return;

        // Month Year header
        SimpleDateFormat monthYearSdf = new SimpleDateFormat("LLLL yyyy", Locale.getDefault());
        String monthTitle = monthYearSdf.format(viewCalendar.getTime());
        if (monthTitle.length() > 1) {
            monthTitle = monthTitle.substring(0, 1).toUpperCase(Locale.getDefault()) + monthTitle.substring(1);
        }
        tvMonthYear.setText(monthTitle);

        int year = viewCalendar.get(Calendar.YEAR);
        int month = viewCalendar.get(Calendar.MONTH);

        Calendar firstOfMonth = Calendar.getInstance();
        firstOfMonth.set(year, month, 1, 12, 0, 0);
        firstOfMonth.set(Calendar.MILLISECOND, 0);

        int maxDays = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH);
        // Monday-based column offset (0 = Monday ... 6 = Sunday)
        int firstDayCol = (firstOfMonth.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        int activeDoseDaysCount = 0;
        int defaultColor = ContextCompat.getColor(getContext(), R.color.defaultColor);
        int secondaryColor = ContextCompat.getColor(getContext(), R.color.secondary_text);
        int disabledColor = Color.parseColor("#B0BEC5");

        long effectiveStartDate = 0;
        if (previewFarmaco != null && previewFarmaco.getStartDate() > 0) {
            effectiveStartDate = previewFarmaco.getStartDate();
        } else {
            effectiveStartDate = today.getTimeInMillis();
        }

        for (int i = 0; i < 42; i++) {
            TextView cell = dayCells[i];
            int dayNumber = i - firstDayCol + 1;

            if (dayNumber < 1 || dayNumber > maxDays) {
                cell.setText("");
                cell.setBackground(null);
                cell.setVisibility(INVISIBLE);
                continue;
            }

            cell.setVisibility(VISIBLE);
            cell.setText(String.valueOf(dayNumber));

            Calendar dayCal = Calendar.getInstance();
            dayCal.set(year, month, dayNumber, 12, 0, 0);
            dayCal.set(Calendar.MILLISECOND, 0);

            boolean isCurrentDay = isSameDay(dayCal, today);
            boolean isBeforeStart = Farmaco.getCalendarDayDiff(effectiveStartDate, dayCal.getTimeInMillis()) < 0;
            boolean isAfterFinish = !isForever && (finishMillis > 0) &&
                    (Farmaco.getCalendarDayDiff(finishMillis, dayCal.getTimeInMillis()) > 0);

            boolean isOutsideLimits = isBeforeStart || isAfterFinish;

            boolean isActive = false;
            if (previewFarmaco != null && !isOutsideLimits) {
                isActive = previewFarmaco.isDateActive(dayCal);
            }

            if (isOutsideLimits) {
                cell.setBackground(null);
                cell.setTextColor(disabledColor);
                cell.setTypeface(Typeface.DEFAULT);
                if (isCurrentDay) {
                    cell.setBackgroundResource(R.drawable.bg_calendar_day_disabled_today);
                    cell.setTextColor(disabledColor);
                    cell.setTypeface(Typeface.DEFAULT_BOLD);
                }
            } else if (isActive) {
                activeDoseDaysCount++;
                cell.setTypeface(Typeface.DEFAULT_BOLD);
                if (isCurrentDay) {
                    cell.setBackgroundResource(R.drawable.bg_calendar_day_active_today);
                    cell.setTextColor(Color.WHITE);
                } else {
                    cell.setBackgroundResource(R.drawable.bg_calendar_day_active);
                    cell.setTextColor(defaultColor);
                }
            } else if (isCurrentDay) {
                cell.setBackgroundResource(R.drawable.bg_calendar_day_today);
                cell.setTextColor(defaultColor);
                cell.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                // Inactive / Rest day in active therapy period (engrey)
                cell.setBackground(null);
                cell.setTextColor(secondaryColor);
                cell.setTypeface(Typeface.DEFAULT);
            }
        }

        if (tvMonthlyDosesSummary != null) {
            tvMonthlyDosesSummary.setText(getContext().getString(
                    R.string.therapy_preview_doses_this_month, activeDoseDaysCount));
        }
    }

    private boolean isSameDay(Calendar c1, Calendar c2) {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR);
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
