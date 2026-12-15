package swimminsparrow.ricordamelo.ui.alarms;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import swimminsparrow.ricordamelo.core.utils.ImageUtils;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.content.Context;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.imageview.ShapeableImageView;

import swimminsparrow.ricordamelo.ui.common.CommonSnackbar;
import swimminsparrow.ricordamelo.ui.common.WheelTimePickerBottomSheet;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;

import swimminsparrow.ricordamelo.ui.common.Dialogs.DialogBuilder;
import swimminsparrow.ricordamelo.R;
import swimminsparrow.ricordamelo.config.Constants;
import swimminsparrow.ricordamelo.core.data.dao.FarmacoDao;
import swimminsparrow.ricordamelo.core.data.models.Farmaco;
import swimminsparrow.ricordamelo.core.data.models.ReminderTime;
import swimminsparrow.ricordamelo.core.utils.AppExecutors;
import swimminsparrow.ricordamelo.core.utils.SpockLogger;

public class NewAlarmFragment extends Fragment {
    private static final String TAG = "NuovoRicordamelo";

    private static final int[] DAY_BUTTON_IDS = {
            R.id.mDomenica, R.id.mLunedi, R.id.mMartedi, R.id.mMercoledi,
            R.id.mGiovedi, R.id.mVenerdi, R.id.mSabato
    };

    // UI
    private CheckBox mForever;
    private TextView dataFine;
    private ShapeableImageView mFoto;
    private TextView mEditOrari, mNome;
    private ChipGroup chipGroupOrari;
    private View buttonEmptyAddTime;
    private View rootView;
    private View toggleDurationForever;
    private View toggleDurationUntil;
    private ImageView ivDurationForever;
    private ImageView ivDurationUntil;
    private TextView tvDurationForever;
    private TextView tvDurationUntil;
    private View containerDurationUntil;
    private View rowStartDatePicker;
    private TextView tvTreatmentStartDate;
    private TextView tvDurationRemaining;

    // Schedule Modes
    public static final int SCHEDULE_MODE_EVERYDAY = 0;
    public static final int SCHEDULE_MODE_WEEKDAYS = 1;
    public static final int SCHEDULE_MODE_INTERVAL = 2;
    public static final int SCHEDULE_MODE_CYCLE    = 3;

    private View cardModeEveryday;
    private ImageView ivCheckEveryday;

    private View cardModeWeekdays;
    private View headerModeWeekdays;
    private ImageView ivCheckWeekdays;
    private LinearLayout layoutDaysContainer;

    private View cardModeInterval;
    private View headerModeInterval;
    private ImageView ivCheckInterval;
    private View containerModeInterval;
    private View btnIntervalMinus;
    private View btnIntervalPlus;
    private TextView tvIntervalValue;

    private View cardModeCycle;
    private View headerModeCycle;
    private ImageView ivCheckCycle;
    private View containerModeCycle;
    private View btnCycleOnMinus;
    private View btnCycleOnPlus;
    private TextView tvCycleOnValue;
    private View btnCycleOffMinus;
    private View btnCycleOffPlus;
    private TextView tvCycleOffValue;

    private swimminsparrow.ricordamelo.ui.common.TherapyCalendarView therapyCalendarView;

    // State
    private int currentScheduleMode = SCHEDULE_MODE_EVERYDAY;
    private int intervalDays = 2;
    private int cycleOnDays = 10;
    private int cycleOffDays = 5;
    private GregorianCalendar startDate;

    private boolean isEditMode = false;
    private boolean isDirty = false;
    private OnBackPressedCallback backPressedCallback;
    private final ArrayList<ReminderTime> reminderTimes = new ArrayList<>();
    private final ArrayList<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));
    private GregorianCalendar whenToFinish;

    private Farmaco farmaco;

    private final ActivityResultLauncher<Intent> photoLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Constants.IMAGELOADED_RESULTCODE) {
                    try {
                        Intent data = result.getData();
                        if (data == null)
                            return;
                        String path = data.getStringExtra("imagePath");
                        if (path == null)
                            return;

                        farmaco.setImagePath(path);
                        Bitmap datiFoto = ImageUtils.loadBitmapWithExifRotation(new File(path), 600);
                        if (datiFoto != null) {
                            mFoto.setImageBitmap(datiFoto);
                        }
                        isDirty = true;
                        SpockLogger.info(TAG, "Image loaded from " + path);
                    } catch (Exception e) {
                        SpockLogger.errorLogWithToast(requireContext(), NewAlarmFragment.class, null, e);
                    }
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_newalarm, container, false);
        return rootView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bindViews();
        setupInitialState();

        // FIX 3: getIntent() → arguments Bundle (Fragment receives args, not Intents)
        Bundle args = getArguments();
        this.farmaco = new Farmaco();
        if (args != null) {
            isEditMode = args.getBoolean("CambiaTextview", false);
            int farmacoId = args.getInt("id", -1);

            if (isEditMode) {
                this.farmaco = FarmacoDao.getInstance(requireContext()).getById(farmacoId);

                populateUIForEditing();
            }
        }

        setupListeners();
        setupBackNavigationHandler();
    }

    private void setupBackNavigationHandler() {
        backPressedCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isDirty) {
                    showUnsavedChangesDialog();
                } else {
                    setEnabled(false);
                    requireActivity().getOnBackPressedDispatcher().onBackPressed();
                }
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backPressedCallback);
    }

    private void showUnsavedChangesDialog() {
        new DialogBuilder(requireContext(), DialogBuilder.Type.WARNING)
                .setTitleText(getString(R.string.attenzione))
                .setContentText(getString(R.string.unsaved_changes_message))
                .setConfirmText(getString(R.string.unsaved_changes_discard))
                .setCancelText(getString(R.string.unsaved_changes_keep_editing))
                .setConfirmButtonDestructive(true)
                .setConfirmClickListener(sDialog -> {
                    isDirty = false;
                    if (backPressedCallback != null) {
                        backPressedCallback.setEnabled(false);
                    }
                    requireActivity().getOnBackPressedDispatcher().onBackPressed();
                })
                .show();
    }

    private void bindViews() {
        mEditOrari = rootView.findViewById(R.id.editOrari);
        mFoto = rootView.findViewById(R.id.mFoto);
        mNome = rootView.findViewById(R.id.mNome);
        mForever = rootView.findViewById(R.id.mForever);
        dataFine = rootView.findViewById(R.id.dataFine);
        chipGroupOrari = rootView.findViewById(R.id.chipGroupOrari);
        toggleDurationForever = rootView.findViewById(R.id.toggle_duration_forever);
        toggleDurationUntil = rootView.findViewById(R.id.toggle_duration_until);
        ivDurationForever = rootView.findViewById(R.id.iv_duration_forever);
        ivDurationUntil = rootView.findViewById(R.id.iv_duration_until);
        tvDurationForever = rootView.findViewById(R.id.tv_duration_forever);
        tvDurationUntil = rootView.findViewById(R.id.tv_duration_until);
        containerDurationUntil = rootView.findViewById(R.id.container_duration_until);
        rowStartDatePicker = rootView.findViewById(R.id.row_start_date_picker);
        tvTreatmentStartDate = rootView.findViewById(R.id.tvTreatmentStartDate);
        tvDurationRemaining = rootView.findViewById(R.id.tvDurationRemaining);
        buttonEmptyAddTime = rootView.findViewById(R.id.button_empty_add_time);
        if (buttonEmptyAddTime != null) {
            buttonEmptyAddTime.setOnClickListener(v -> showTimePicker());
        }

        cardModeEveryday = rootView.findViewById(R.id.card_mode_everyday);
        ivCheckEveryday = rootView.findViewById(R.id.iv_check_everyday);

        cardModeWeekdays = rootView.findViewById(R.id.card_mode_weekdays);
        headerModeWeekdays = rootView.findViewById(R.id.header_mode_weekdays);
        ivCheckWeekdays = rootView.findViewById(R.id.iv_check_weekdays);
        layoutDaysContainer = rootView.findViewById(R.id.layout_days_container);

        cardModeInterval = rootView.findViewById(R.id.card_mode_interval);
        headerModeInterval = rootView.findViewById(R.id.header_mode_interval);
        ivCheckInterval = rootView.findViewById(R.id.iv_check_interval);
        containerModeInterval = rootView.findViewById(R.id.container_mode_interval);
        btnIntervalMinus = rootView.findViewById(R.id.btn_interval_minus);
        btnIntervalPlus = rootView.findViewById(R.id.btn_interval_plus);
        tvIntervalValue = rootView.findViewById(R.id.tv_interval_value);

        cardModeCycle = rootView.findViewById(R.id.card_mode_cycle);
        headerModeCycle = rootView.findViewById(R.id.header_mode_cycle);
        ivCheckCycle = rootView.findViewById(R.id.iv_check_cycle);
        containerModeCycle = rootView.findViewById(R.id.container_mode_cycle);
        btnCycleOnMinus = rootView.findViewById(R.id.btn_cycle_on_minus);
        btnCycleOnPlus = rootView.findViewById(R.id.btn_cycle_on_plus);
        tvCycleOnValue = rootView.findViewById(R.id.tv_cycle_on_value);
        btnCycleOffMinus = rootView.findViewById(R.id.btn_cycle_off_minus);
        btnCycleOffPlus = rootView.findViewById(R.id.btn_cycle_off_plus);
        tvCycleOffValue = rootView.findViewById(R.id.tv_cycle_off_value);

        therapyCalendarView = rootView.findViewById(R.id.therapy_calendar_view);
    }

    private void setupInitialState() {
        startDate = (GregorianCalendar) GregorianCalendar.getInstance();
        startDate.set(Calendar.HOUR_OF_DAY, 0);
        startDate.set(Calendar.MINUTE, 0);
        startDate.set(Calendar.SECOND, 0);
        startDate.set(Calendar.MILLISECOND, 0);

        whenToFinish = (GregorianCalendar) GregorianCalendar.getInstance();
        whenToFinish.add(Calendar.DAY_OF_YEAR, 7);
        whenToFinish.set(Calendar.HOUR_OF_DAY, 23);
        whenToFinish.set(Calendar.MINUTE, 59);
        whenToFinish.set(Calendar.SECOND, 59);
        whenToFinish.set(Calendar.MILLISECOND, 999);
        if (mForever != null) {
            mForever.setChecked(true);
        }
        updateDurationUI(true);

        if (toggleDurationForever != null) {
            toggleDurationForever.setOnClickListener(v -> {
                if (mForever != null)
                    mForever.setChecked(true);
                resetStartAndEndDatesToDefault();
                updateDurationUI(true);
                isDirty = true;
            });
        }
        if (toggleDurationUntil != null) {
            toggleDurationUntil.setOnClickListener(v -> {
                if (mForever != null)
                    mForever.setChecked(false);
                updateDurationUI(false);
                isDirty = true;
            });
        }

        if (cardModeEveryday != null) {
            cardModeEveryday.setOnClickListener(v -> {
                updateScheduleModeUI(SCHEDULE_MODE_EVERYDAY, true);
                isDirty = true;
            });
        }
        if (headerModeWeekdays != null) {
            headerModeWeekdays.setOnClickListener(v -> {
                boolean wasEveryday = !days.contains(0);
                updateScheduleModeUI(SCHEDULE_MODE_WEEKDAYS, true);
                if (wasEveryday) {
                    for (int i = 0; i < 7; i++) {
                        days.set(i, 0);
                        colorizeButton(i);
                    }
                }
                isDirty = true;
            });
        }
        if (headerModeInterval != null) {
            headerModeInterval.setOnClickListener(v -> {
                updateScheduleModeUI(SCHEDULE_MODE_INTERVAL, true);
                isDirty = true;
            });
        }
        if (headerModeCycle != null) {
            headerModeCycle.setOnClickListener(v -> {
                updateScheduleModeUI(SCHEDULE_MODE_CYCLE, true);
                isDirty = true;
            });
        }

        setupScheduleControlsListeners();

        mNome.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                isDirty = true;
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        renderTimeChips();
        setupDaysUI();
        updateScheduleModeUI(SCHEDULE_MODE_EVERYDAY, false);
        isDirty = false;
    }

    private void setupListeners() {
        View.OnClickListener listener = view -> {
            int viewId = view.getId();
            if (viewId == R.id.button_save)
                saveFarmaco();
            else if (viewId == R.id.button_cancella)
                removeOrario();
            else if (viewId == R.id.button_orario)
                showTimePicker();
            else if (viewId == R.id.row_date_picker)
                showDatePickerDialog();
            else if (viewId == R.id.row_start_date_picker)
                showStartDatePickerDialog();
            else if (viewId == R.id.mFoto || viewId == R.id.editPhotoText || viewId == R.id.photo_container)
                pickPhoto();
            else if (viewId == R.id.mLunedi)
                selectDay(1);
            else if (viewId == R.id.mMartedi)
                selectDay(2);
            else if (viewId == R.id.mMercoledi)
                selectDay(3);
            else if (viewId == R.id.mGiovedi)
                selectDay(4);
            else if (viewId == R.id.mVenerdi)
                selectDay(5);
            else if (viewId == R.id.mSabato)
                selectDay(6);
            else if (viewId == R.id.mDomenica)
                selectDay(0);
        };

        int[] buttonIds = {
                R.id.button_save, R.id.button_cancella, R.id.button_orario,
                R.id.row_date_picker, R.id.row_start_date_picker, R.id.mFoto, R.id.editPhotoText,
                R.id.photo_container,
                R.id.mLunedi, R.id.mMartedi, R.id.mMercoledi, R.id.mGiovedi,
                R.id.mVenerdi, R.id.mSabato, R.id.mDomenica
        };
        for (int btnId : buttonIds) {
            View v = rootView.findViewById(btnId);
            if (v != null)
                v.setOnClickListener(listener);
        }
    }

    private void populateUIForEditing() {

        mNome.setText(this.farmaco.getNome());

        // FIX 6: toolbar.setTitle() from fragment →
        // update Activity's action bar title
        requireActivity().setTitle(getString(R.string.modifica) + " " + this.farmaco.getNome());

        String imgPath = this.farmaco.getImagePath();
        if (imgPath != null && !imgPath.isEmpty() && !"null".equalsIgnoreCase(imgPath)) {
            File imgFile = new File(imgPath);
            if (imgFile.exists()) {
                Bitmap preview = ImageUtils.loadBitmapWithExifRotation(imgFile, 600);
                if (preview != null) {
                    mFoto.setImageBitmap(preview);
                }
            }
        }

        for (ReminderTime rt : this.farmaco.getTimes()) {
            addOrario(rt.getHour(), rt.getMinute());
        }

        if (this.farmaco.getStartDate() > 0) {
            startDate.setTimeInMillis(this.farmaco.getStartDate());
            startDate.set(Calendar.HOUR_OF_DAY, 0);
            startDate.set(Calendar.MINUTE, 0);
            startDate.set(Calendar.SECOND, 0);
            startDate.set(Calendar.MILLISECOND, 0);
        }

        if (this.farmaco.getScheduleType() == Farmaco.SCHEDULE_TYPE_INTERVAL) {
            intervalDays = Math.max(2, this.farmaco.getIntervalDays());
            updateScheduleModeUI(SCHEDULE_MODE_INTERVAL, false);
            updateIntervalValuesUI();
        } else if (this.farmaco.getScheduleType() == Farmaco.SCHEDULE_TYPE_CYCLE) {
            cycleOnDays = Math.max(1, this.farmaco.getCycleOn());
            cycleOffDays = Math.max(1, this.farmaco.getCycleOff());
            updateScheduleModeUI(SCHEDULE_MODE_CYCLE, false);
            updateCycleValuesUI();
        } else {
            for (int i = 0; i < 7; i++) {
                days.set(i, this.farmaco.getDay(i));
                colorizeButton(i);
            }
            boolean isEveryday = !days.contains(0);
            updateScheduleModeUI(isEveryday ? SCHEDULE_MODE_EVERYDAY : SCHEDULE_MODE_WEEKDAYS, false);
        }

        boolean forever = this.farmaco.isForever();
        if (mForever != null) {
            mForever.setChecked(forever);
        }
        if (!forever) {
            whenToFinish.setTimeInMillis(this.farmaco.getWhenToFinish());
            whenToFinish.set(Calendar.HOUR_OF_DAY, 23);
            whenToFinish.set(Calendar.MINUTE, 59);
            whenToFinish.set(Calendar.SECOND, 59);
            whenToFinish.set(Calendar.MILLISECOND, 999);
        }
        updateDurationUI(forever);

        isDirty = false;
    }

    private void showTimePicker() {
        Calendar now = Calendar.getInstance();
        WheelTimePickerBottomSheet picker = WheelTimePickerBottomSheet.newInstance(
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE)
        );
        picker.setOnTimeSetListener(this::addOrario);
        picker.show(getParentFragmentManager(), "wheel_time_picker");
    }

    private String getImgFilename() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.getDefault())
                .format(new Date()) + ".jpg";
    }

    private void pickPhoto() {
        try {
            // If the alarm already has an image, reuse that path so PhotoPickerFragment
            // can pre-load and display the existing photo. Only generate a fresh file
            // when there is no image yet.
            String existingPath = farmaco != null ? farmaco.getImagePath() : null;
            boolean hasExisting = existingPath != null
                    && !existingPath.isEmpty()
                    && !"null".equalsIgnoreCase(existingPath)
                    && new File(existingPath).exists();

            File dest;
            if (hasExisting) {
                dest = new File(existingPath);
            } else {
                dest = swimminsparrow.ricordamelo.core.utils.StorageUtils.getImage(
                        requireContext(), getImgFilename());
            }

            Intent photoIntent = new Intent(requireContext(),
                    swimminsparrow.ricordamelo.ui.images.PhotoPickerActivity.class);
            photoIntent.putExtra("destinationFile", dest.getAbsolutePath());
            photoIntent.putExtra("placeholderRes", R.drawable.default_pill);
            photoIntent.putExtra("title", getString(R.string.medication_photo_title));
            photoLauncher.launch(photoIntent);
        } catch (Exception e) {
            SpockLogger.errorLogWithToast(requireContext(), NewAlarmFragment.class, null, e);
        }
    }

    private void saveFarmaco() {
        String nome = mNome.getText().toString().trim();

        if (nome.isEmpty()) {
            DialogBuilder.errorDialog(requireContext(), getString(R.string.attenzione), getString(R.string.message14));
        } else if (mEditOrari.getText().toString().isEmpty()) {
            DialogBuilder.errorDialog(requireContext(), getString(R.string.attenzione), getString(R.string.message16));
        } else if (currentScheduleMode == SCHEDULE_MODE_WEEKDAYS && !days.contains(1)) {
            DialogBuilder.errorDialog(requireContext(), getString(R.string.attenzione),
                    getString(R.string.no_day_selected));
        } else {
            final Context appContext = requireContext().getApplicationContext();
            final int forever = mForever.isChecked() ? 1 : 0;
            final long finishMillis = whenToFinish.getTimeInMillis();
            final String imgPath = farmaco != null ? farmaco.getImagePath() : null;
            final ArrayList<ReminderTime> timesCopy = new ArrayList<>(reminderTimes);
            final ArrayList<Integer> daysCopy = new ArrayList<>(days);

            final int scheduleTypeToSave;
            final int intervalDaysToSave;
            final int cycleOnToSave;
            final int cycleOffToSave;
            final long startDateToSave = (startDate != null) ? startDate.getTimeInMillis() : System.currentTimeMillis();

            if (currentScheduleMode == SCHEDULE_MODE_INTERVAL) {
                scheduleTypeToSave = Farmaco.SCHEDULE_TYPE_INTERVAL;
                intervalDaysToSave = intervalDays;
                cycleOnToSave = 0;
                cycleOffToSave = 0;
                for (int i = 0; i < 7; i++) daysCopy.set(i, 1);
            } else if (currentScheduleMode == SCHEDULE_MODE_CYCLE) {
                scheduleTypeToSave = Farmaco.SCHEDULE_TYPE_CYCLE;
                intervalDaysToSave = 1;
                cycleOnToSave = cycleOnDays;
                cycleOffToSave = cycleOffDays;
                for (int i = 0; i < 7; i++) daysCopy.set(i, 1);
            } else {
                scheduleTypeToSave = Farmaco.SCHEDULE_TYPE_WEEKLY;
                intervalDaysToSave = 1;
                cycleOnToSave = 1;
                cycleOffToSave = 0;
                if (currentScheduleMode == SCHEDULE_MODE_EVERYDAY) {
                    for (int i = 0; i < 7; i++) daysCopy.set(i, 1);
                }
            }

            AppExecutors.getInstance().diskIO().execute(() -> {
                if (FarmacoDao.getInstance(appContext).existsByName(nome) && !isEditMode) {
                    AppExecutors.getInstance().mainThread().execute(() -> {
                        if (!isAdded() || getContext() == null) return;
                        DialogBuilder.errorDialog(requireContext(), nome + " " + getString(R.string.dialog_t_3),
                                nome + " " + getString(R.string.dialog_s_7));
                    });
                    return;
                }

                Farmaco.Builder builder = new Farmaco.Builder()
                        .nome(nome)
                        .times(timesCopy)
                        .imagePath(imgPath)
                        .days(daysCopy)
                        .whenToFinish(finishMillis)
                        .forever(forever)
                        .scheduleType(scheduleTypeToSave)
                        .intervalDays(intervalDaysToSave)
                        .cycleOn(cycleOnToSave)
                        .cycleOff(cycleOffToSave)
                        .startDate(startDateToSave);

                if (isEditMode) {
                    builder.id(farmaco.getId());
                    Farmaco f = builder.build();
                    f.ordinaOrari();
                    FarmacoDao.getInstance(appContext).update(farmaco.getId(), f);
                } else {
                    Farmaco f = builder.build();
                    f.ordinaOrari();
                    FarmacoDao.getInstance(appContext).insert(f);
                }

                AppExecutors.getInstance().mainThread().execute(() -> {
                    if (!isAdded() || getContext() == null) return;
                    isDirty = false;
                    if (backPressedCallback != null) {
                        backPressedCallback.setEnabled(false);
                    }

                    FragmentActivity activity = getActivity();
                    navigateBack();
                    CommonSnackbar.show(activity, R.string.reminder_saved);
                });
            });
        }
    }

    private void navigateBack() {

        androidx.navigation.Navigation
                .findNavController(requireView())
                .popBackStack();
    }

    private void selectDay(int daySelected) {
        days.set(daySelected, days.get(daySelected) == 0 ? 1 : 0);
        colorizeButton(daySelected);
        updateTherapyCalendarPreview();
        isDirty = true;
    }

    private void setupDaysUI() {
        java.text.DateFormatSymbols dfs = java.text.DateFormatSymbols.getInstance(Locale.getDefault());
        String[] weekdays = dfs.getWeekdays();
        int[] calDays = {
                Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
                Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
        };

        for (int i = 0; i < 7; i++) {
            swimminsparrow.ricordamelo.ui.common.CapsuleDayButton btn = rootView.findViewById(DAY_BUTTON_IDS[i]);
            if (btn != null) {
                String rawName = weekdays[calDays[i]];
                if (rawName != null && !rawName.isEmpty()) {
                    String capitalized = rawName.substring(0, 1).toUpperCase(Locale.getDefault())
                            + rawName.substring(1);
                    btn.setText(capitalized);
                }
                btn.setChecked(days.get(i) == 1);
            }
        }
    }

    private void colorizeButton(int dayIndex) {
        if (dayIndex < 0 || dayIndex >= DAY_BUTTON_IDS.length || rootView == null)
            return;
        swimminsparrow.ricordamelo.ui.common.CapsuleDayButton btn = rootView.findViewById(DAY_BUTTON_IDS[dayIndex]);
        if (btn == null)
            return;
        btn.setChecked(days.get(dayIndex) == 1);
    }

    private void updateScheduleModeUI(int mode) {
        updateScheduleModeUI(mode, false);
    }

    private void updateScheduleModeUI(int mode, boolean animate) {
        if (!isAdded() || getContext() == null) return;
        currentScheduleMode = mode;

        if (animate && rootView instanceof ViewGroup) {
            ChangeBounds transition = new ChangeBounds();
            transition.setDuration(220);
            transition.setInterpolator(new FastOutSlowInInterpolator());
            TransitionManager.beginDelayedTransition((ViewGroup) rootView, transition);
        }

        boolean isEveryday = (mode == SCHEDULE_MODE_EVERYDAY);
        boolean isWeekdays = (mode == SCHEDULE_MODE_WEEKDAYS);
        boolean isInterval = (mode == SCHEDULE_MODE_INTERVAL);
        boolean isCycle    = (mode == SCHEDULE_MODE_CYCLE);

        if (cardModeEveryday != null) {
            cardModeEveryday.setBackgroundResource(isEveryday ? R.drawable.bg_schedule_card_selected : R.drawable.bg_schedule_card_unselected);
        }
        if (ivCheckEveryday != null) {
            ivCheckEveryday.setImageResource(isEveryday ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        }

        if (cardModeWeekdays != null) {
            cardModeWeekdays.setBackgroundResource(isWeekdays ? R.drawable.bg_schedule_card_selected : R.drawable.bg_schedule_card_unselected);
        }
        if (ivCheckWeekdays != null) {
            ivCheckWeekdays.setImageResource(isWeekdays ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        }
        if (layoutDaysContainer != null) {
            layoutDaysContainer.setVisibility(isWeekdays ? View.VISIBLE : View.GONE);
        }

        if (cardModeInterval != null) {
            cardModeInterval.setBackgroundResource(isInterval ? R.drawable.bg_schedule_card_selected : R.drawable.bg_schedule_card_unselected);
        }
        if (ivCheckInterval != null) {
            ivCheckInterval.setImageResource(isInterval ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        }
        if (containerModeInterval != null) {
            containerModeInterval.setVisibility(isInterval ? View.VISIBLE : View.GONE);
        }

        if (cardModeCycle != null) {
            cardModeCycle.setBackgroundResource(isCycle ? R.drawable.bg_schedule_card_selected : R.drawable.bg_schedule_card_unselected);
        }
        if (ivCheckCycle != null) {
            ivCheckCycle.setImageResource(isCycle ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        }
        if (containerModeCycle != null) {
            containerModeCycle.setVisibility(isCycle ? View.VISIBLE : View.GONE);
        }

        if (isEveryday) {
            for (int i = 0; i < 7; i++) {
                days.set(i, 1);
            }
        } else if (isInterval) {
            updateIntervalValuesUI();
        } else if (isCycle) {
            updateCycleValuesUI();
        }
        updateTherapyCalendarPreview();
    }

    private void setupScheduleControlsListeners() {
        // Interval Stepper
        if (btnIntervalMinus != null) {
            btnIntervalMinus.setOnClickListener(v -> {
                if (intervalDays > 2) {
                    intervalDays--;
                    updateIntervalValuesUI();
                    isDirty = true;
                }
            });
        }
        if (btnIntervalPlus != null) {
            btnIntervalPlus.setOnClickListener(v -> {
                if (intervalDays < 365) {
                    intervalDays++;
                    updateIntervalValuesUI();
                    isDirty = true;
                }
            });
        }

        // Cycle Steppers
        if (btnCycleOnMinus != null) {
            btnCycleOnMinus.setOnClickListener(v -> {
                if (cycleOnDays > 1) {
                    cycleOnDays--;
                    updateCycleValuesUI();
                    isDirty = true;
                }
            });
        }
        if (btnCycleOnPlus != null) {
            btnCycleOnPlus.setOnClickListener(v -> {
                if (cycleOnDays < 365) {
                    cycleOnDays++;
                    updateCycleValuesUI();
                    isDirty = true;
                }
            });
        }

        if (btnCycleOffMinus != null) {
            btnCycleOffMinus.setOnClickListener(v -> {
                if (cycleOffDays > 1) {
                    cycleOffDays--;
                    updateCycleValuesUI();
                    isDirty = true;
                }
            });
        }
        if (btnCycleOffPlus != null) {
            btnCycleOffPlus.setOnClickListener(v -> {
                if (cycleOffDays < 365) {
                    cycleOffDays++;
                    updateCycleValuesUI();
                    isDirty = true;
                }
            });
        }
    }

    private void showStartDatePickerDialog() {
        if (startDate == null) {
            startDate = (GregorianCalendar) GregorianCalendar.getInstance();
        }
        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                R.style.GreenTimePickerTheme,
                (v, year, month, day) -> {
                    startDate.set(Calendar.YEAR, year);
                    startDate.set(Calendar.MONTH, month);
                    startDate.set(Calendar.DAY_OF_MONTH, day);
                    startDate.set(Calendar.HOUR_OF_DAY, 0);
                    startDate.set(Calendar.MINUTE, 0);
                    startDate.set(Calendar.SECOND, 0);
                    startDate.set(Calendar.MILLISECOND, 0);
                    // Ensure whenToFinish is after startDate (minimum duration: 1 day, i.e. tomorrow relative to start)
                    if (whenToFinish != null && !whenToFinish.after(startDate)) {
                        whenToFinish.setTimeInMillis(startDate.getTimeInMillis());
                        whenToFinish.add(Calendar.DAY_OF_YEAR, 7);
                        whenToFinish.set(Calendar.HOUR_OF_DAY, 23);
                        whenToFinish.set(Calendar.MINUTE, 59);
                        whenToFinish.set(Calendar.SECOND, 59);
                        whenToFinish.set(Calendar.MILLISECOND, 999);
                    }
                    updateDateDisplay();
                    updateTherapyCalendarPreview();
                    isDirty = true;
                },
                startDate.get(Calendar.YEAR),
                startDate.get(Calendar.MONTH),
                startDate.get(Calendar.DAY_OF_MONTH)
        );
        picker.show();
    }

    private void updateIntervalValuesUI() {
        if (!isAdded() || getContext() == null) return;
        String daysUnit = getString(R.string.interval_days_unit);
        if (tvIntervalValue != null) {
            tvIntervalValue.setText(intervalDays + " " + daysUnit);
        }
        updateTherapyCalendarPreview();
    }

    private void updateCycleValuesUI() {
        if (!isAdded() || getContext() == null) return;
        String daysUnit = getString(R.string.interval_days_unit);
        if (tvCycleOnValue != null) {
            tvCycleOnValue.setText(cycleOnDays + " " + daysUnit);
        }
        if (tvCycleOffValue != null) {
            tvCycleOffValue.setText(cycleOffDays + " " + daysUnit);
        }
        updateTherapyCalendarPreview();
    }

    private void updateTherapyCalendarPreview() {
        if (therapyCalendarView == null || !isAdded() || getContext() == null) return;
        Farmaco temp = new Farmaco();
        boolean forever = (mForever != null && mForever.isChecked());
        long finish = (whenToFinish != null) ? whenToFinish.getTimeInMillis() : 0;
        Calendar now = Calendar.getInstance();
        long start = (startDate != null) ? startDate.getTimeInMillis() : now.getTimeInMillis();

        if (currentScheduleMode == SCHEDULE_MODE_INTERVAL) {
            temp.setScheduleType(Farmaco.SCHEDULE_TYPE_INTERVAL);
            temp.setIntervalDays(intervalDays);
            temp.setStartDate(start);
        } else if (currentScheduleMode == SCHEDULE_MODE_CYCLE) {
            temp.setScheduleType(Farmaco.SCHEDULE_TYPE_CYCLE);
            temp.setCycleOn(cycleOnDays);
            temp.setIntervalDays(1);
            temp.setCycleOff(cycleOffDays);
            temp.setStartDate(start);
        } else if (currentScheduleMode == SCHEDULE_MODE_EVERYDAY) {
            temp.setScheduleType(Farmaco.SCHEDULE_TYPE_WEEKLY);
            List<Integer> everyDayList = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));
            temp.setDays(everyDayList);
            temp.setStartDate(start);
        } else { // SCHEDULE_MODE_WEEKDAYS
            temp.setScheduleType(Farmaco.SCHEDULE_TYPE_WEEKLY);
            temp.setDays(new ArrayList<>(days));
            temp.setStartDate(start);
        }

        therapyCalendarView.setTherapy(temp, forever, finish);
    }

    private void updateDurationUI(boolean forever) {
        int colorDefault = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.defaultColor);
        int colorPrimaryText = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.primary_text);

        if (toggleDurationForever != null) {
            toggleDurationForever.setBackgroundResource(
                    forever ? R.drawable.bg_segmented_item_active : R.drawable.bg_segmented_item_inactive);
        }
        if (ivDurationForever != null) {
            ivDurationForever
                    .setImageTintList(android.content.res.ColorStateList.valueOf(forever ? Color.WHITE : colorDefault));
        }
        if (tvDurationForever != null) {
            tvDurationForever.setTextColor(forever ? Color.WHITE : colorPrimaryText);
        }

        if (toggleDurationUntil != null) {
            toggleDurationUntil.setBackgroundResource(
                    !forever ? R.drawable.bg_segmented_item_active : R.drawable.bg_segmented_item_inactive);
        }
        if (ivDurationUntil != null) {
            ivDurationUntil.setImageTintList(
                    android.content.res.ColorStateList.valueOf(!forever ? Color.WHITE : colorDefault));
        }
        if (tvDurationUntil != null) {
            tvDurationUntil.setTextColor(!forever ? Color.WHITE : colorPrimaryText);
        }


        if (containerDurationUntil != null) {
            containerDurationUntil.setVisibility(forever ? View.GONE : View.VISIBLE);
        }
        if (!forever) {
            updateDateDisplay();
        }
        updateTherapyCalendarPreview();
    }

    private void resetStartAndEndDatesToDefault() {
        if (startDate == null) {
            startDate = (GregorianCalendar) GregorianCalendar.getInstance();
        } else {
            startDate.setTimeInMillis(System.currentTimeMillis());
        }
        startDate.set(Calendar.HOUR_OF_DAY, 0);
        startDate.set(Calendar.MINUTE, 0);
        startDate.set(Calendar.SECOND, 0);
        startDate.set(Calendar.MILLISECOND, 0);

        if (whenToFinish == null) {
            whenToFinish = (GregorianCalendar) GregorianCalendar.getInstance();
        } else {
            whenToFinish.setTimeInMillis(System.currentTimeMillis());
        }
        whenToFinish.add(Calendar.DAY_OF_YEAR, 7);
        whenToFinish.set(Calendar.HOUR_OF_DAY, 23);
        whenToFinish.set(Calendar.MINUTE, 59);
        whenToFinish.set(Calendar.SECOND, 59);
        whenToFinish.set(Calendar.MILLISECOND, 999);

        updateDateDisplay();
    }

    private void updateDateDisplay() {
        if (tvTreatmentStartDate != null && startDate != null) {
            SimpleDateFormat sdfStart = new SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault());
            String formattedStart = sdfStart.format(startDate.getTime());
            if (formattedStart.length() > 0) {
                formattedStart = formattedStart.substring(0, 1).toUpperCase(Locale.getDefault()) + formattedStart.substring(1);
            }
            tvTreatmentStartDate.setText(formattedStart);
        }

        if (dataFine != null && whenToFinish != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault());
            String formatted = sdf.format(whenToFinish.getTime());
            if (formatted.length() > 0) {
                formatted = formatted.substring(0, 1).toUpperCase(Locale.getDefault()) + formatted.substring(1);
            }
            dataFine.setText(formatted);

            Calendar startCal = (startDate != null) ? (Calendar) startDate.clone() : Calendar.getInstance();
            startCal.set(Calendar.HOUR_OF_DAY, 0);
            startCal.set(Calendar.MINUTE, 0);
            startCal.set(Calendar.SECOND, 0);
            startCal.set(Calendar.MILLISECOND, 0);

            Calendar target = (Calendar) whenToFinish.clone();
            target.set(Calendar.HOUR_OF_DAY, 0);
            target.set(Calendar.MINUTE, 0);
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);

            long diffMillis = target.getTimeInMillis() - startCal.getTimeInMillis();
            long diffDays = Math.round((double) diffMillis / (24 * 60 * 60 * 1000));

            if (tvDurationRemaining != null) {
                if (diffDays <= 0) {
                    tvDurationRemaining.setText(R.string.treatment_duration_1day);
                } else if (diffDays == 1) {
                    tvDurationRemaining.setText(R.string.treatment_duration_1day);
                } else {
                    tvDurationRemaining.setText(getString(R.string.treatment_duration_days, diffDays));
                }
            }
        }
    }

    private void showDatePickerDialog() {
        Calendar minDate = (startDate != null) ? (Calendar) startDate.clone() : Calendar.getInstance();
        minDate.add(Calendar.DAY_OF_YEAR, 1);
        Calendar maxDate = (startDate != null) ? (Calendar) startDate.clone() : Calendar.getInstance();
        maxDate.add(Calendar.YEAR, 2);

        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                R.style.GreenTimePickerTheme,
                (v, year, month, day) -> {
                    whenToFinish.set(Calendar.YEAR, year);
                    whenToFinish.set(Calendar.MONTH, month);
                    whenToFinish.set(Calendar.DAY_OF_MONTH, day);
                    whenToFinish.set(Calendar.HOUR_OF_DAY, 23);
                    whenToFinish.set(Calendar.MINUTE, 59);
                    whenToFinish.set(Calendar.SECOND, 59);
                    whenToFinish.set(Calendar.MILLISECOND, 999);
                    updateDateDisplay();
                    updateTherapyCalendarPreview();
                    isDirty = true;
                },
                whenToFinish.get(Calendar.YEAR),
                whenToFinish.get(Calendar.MONTH),
                whenToFinish.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(minDate.getTimeInMillis());
        picker.getDatePicker().setMaxDate(maxDate.getTimeInMillis());
        picker.show();
    }

    private void renderTimeChips() {
        if (chipGroupOrari == null)
            return;
        chipGroupOrari.removeAllViews();
        if (reminderTimes.isEmpty()) {
            if (buttonEmptyAddTime != null)
                buttonEmptyAddTime.setVisibility(View.VISIBLE);
            chipGroupOrari.setVisibility(View.GONE);
        } else {
            if (buttonEmptyAddTime != null)
                buttonEmptyAddTime.setVisibility(View.GONE);
            chipGroupOrari.setVisibility(View.VISIBLE);
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (int i = 0; i < reminderTimes.size(); i++) {
                final int index = i;
                Chip chip = (Chip) inflater.inflate(R.layout.item_chip_alarm_time, chipGroupOrari, false);
                chip.setText(reminderTimes.get(i).getFormatted());
                chip.setOnCloseIconClickListener(v -> removeOrarioAt(index));
                chip.setOnClickListener(v -> showTimePickerToEdit(index));
                chipGroupOrari.addView(chip);
            }
            Chip addChip = (Chip) inflater.inflate(R.layout.item_chip_add_time, chipGroupOrari, false);
            addChip.setOnClickListener(v -> showTimePicker());
            chipGroupOrari.addView(addChip);
        }
    }

    private void syncEditOrariText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < reminderTimes.size(); i++) {
            if (i > 0)
                sb.append(";");
            sb.append(reminderTimes.get(i).getFormatted());
        }
        if (mEditOrari != null) {
            mEditOrari.setText(sb.toString());
        }
    }

    private void addOrario(int hour, int minute) {
        reminderTimes.add(new ReminderTime(hour, minute));
        Collections.sort(reminderTimes);
        syncEditOrariText();
        renderTimeChips();
        isDirty = true;
    }

    private void removeOrarioAt(int index) {
        if (index >= 0 && index < reminderTimes.size()) {
            reminderTimes.remove(index);
            syncEditOrariText();
            renderTimeChips();
            isDirty = true;
        }
    }

    private void removeOrario() {
        if (!reminderTimes.isEmpty()) {
            removeOrarioAt(reminderTimes.size() - 1);
        }
    }

    private void editOrarioAt(int index, int hour, int minute) {
        if (index >= 0 && index < reminderTimes.size()) {
            reminderTimes.set(index, new ReminderTime(hour, minute));
            Collections.sort(reminderTimes);
            syncEditOrariText();
            renderTimeChips();
            isDirty = true;
        }
    }

    private void showTimePickerToEdit(int index) {
        if (index < 0 || index >= reminderTimes.size())
            return;
        ReminderTime current = reminderTimes.get(index);
        WheelTimePickerBottomSheet picker = WheelTimePickerBottomSheet.newInstance(
                current.getHour(), current.getMinute());
        picker.setOnTimeSetListener((hourOfDay, minute) -> {
            editOrarioAt(index, hourOfDay, minute);
        });
        picker.show(getParentFragmentManager(), "wheel_time_picker_edit");
    }

    // FIX 14: how to launch this fragment with arguments (replaces new Intent +
    // extras)
    public static NewAlarmFragment newInstance(boolean editMode, int position) {
        NewAlarmFragment fragment = new NewAlarmFragment();
        Bundle args = new Bundle();
        args.putBoolean("CambiaTextview", editMode);
        args.putInt("position", position);
        fragment.setArguments(args);
        return fragment;
    }

}