package iq.hyat.calls;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.DateFormat;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int[] BIT = {5, 6, 0, 1, 2, 3, 4};
    static final String[] DAYN = {"سبت", "أحد", "إثن", "ثلا", "أرب", "خمس", "جمع"};

    int BG, CARD, TXT, MUTED, ACC, ONACC, CHIP;
    boolean night, busy, binding;
    LinearLayout root;
    EditText number;
    Spinner sim;
    Switch enabled, confirmSw;
    TextView heroState, heroSub, heroNext, timing, timerInfo, rangeTv, startTv, endTv, logView;
    Button timerStop;
    Timeline timeline;
    TextView[] dayViews = new TextView[7];
    boolean[] dayOn = new boolean[7];
    List<SubscriptionInfo> sims = new ArrayList<>();
    int start, end;
    final Handler ui = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); ui.postDelayed(this, 30000); }
    };

    // ---------- أدوات مساعدة ----------
    SharedPreferences sp() { return Planner.p(this); }
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) {
        LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(w, h, wt);
        x.setMargins(l, t, r, b);
        return x;
    }

    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    LinearLayout card(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(16));
        box.setBackground(shape(CARD, 20));
        root.addView(box, lp(-1, -2, 0, 0, 0, 0, dp(12)));
        box.addView(text(title, 18, TXT, true));
        return box;
    }

    LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(r, lp(-1, -2, 0, 0, 0, 0, 0));
        return r;
    }

    /** kind: 0 رئيسي، 1 ثانوي، 2 تحذير، 3 أبيض (على البطاقة العلوية)، 4 شفاف (على البطاقة العلوية) */
    Button mk(String label, int kind, Runnable r) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setStateListAnimator(null);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        int bg = kind == 0 ? ACC : kind == 2 ? 0xffC0392B : kind == 3 ? 0xffFFFFFF : kind == 4 ? 0x33FFFFFF : CHIP;
        int fg = kind == 0 ? ONACC : kind == 2 ? 0xffFFFFFF : kind == 3 ? 0xff10253F : kind == 4 ? 0xffFFFFFF : TXT;
        b.setBackground(shape(bg, 14));
        b.setTextColor(fg);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    void pair(LinearLayout parent, String l1, Runnable r1, String l2, Runnable r2) {
        LinearLayout r = row(parent);
        Button a = mk(l1, 1, r1), b = mk(l2, 1, r2);
        a.setTextSize(13);
        b.setTextSize(13);
        r.addView(a, lp(0, dp(46), 1, dp(3), dp(8), dp(3), 0));
        r.addView(b, lp(0, dp(46), 1, dp(3), dp(8), dp(3), 0));
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    String hm(long t) { return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(t)); }
    String when(long t) { return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(t)); }
    String fmt(int m) { return String.format(Locale.US, "%02d:%02d", m / 60, m % 60); }

    void palette() {
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        BG = night ? 0xff0B1220 : 0xffF1F5F9;
        CARD = night ? 0xff142033 : 0xffFFFFFF;
        TXT = night ? 0xffE6EEF7 : 0xff10253F;
        MUTED = night ? 0xff93A4B8 : 0xff52657A;
        ACC = night ? 0xff40D9C4 : 0xff087F8C;
        ONACC = night ? 0xff0B1220 : 0xffFFFFFF;
        CHIP = night ? 0xff22304A : 0xffE2E8F0;
    }

    // ---------- دورة الحياة ----------
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        palette();
        Forwarder.channel(this);
        build();
        permissions();
    }

    @Override public void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handleNotification(); }

    @Override public void onResume() {
        super.onResume();
        if (root != null) { loadSims(); ui.removeCallbacks(tick); ui.post(tick); handleNotification(); }
    }

    @Override public void onPause() { super.onPause(); ui.removeCallbacks(tick); }

    void permissions() {
        List<String> p = new ArrayList<>();
        for (String s : new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE})
            if (checkSelfPermission(s) != PackageManager.PERMISSION_GRANTED) p.add(s);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) p.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!p.isEmpty()) requestPermissions(p.toArray(new String[0]), 1);
    }

    @Override public void onRequestPermissionsResult(int request, String[] p, int[] g) {
        super.onRequestPermissionsResult(request, p, g);
        loadSims();
        refresh();
    }

    // ---------- بناء الواجهة ----------
    void build() {
        SharedPreferences p = sp();
        start = p.getInt("start", 1320);
        end = p.getInt("end", 480);
        int mask = p.getInt("days", 127);
        for (int i = 0; i < 7; i++) dayOn[i] = (mask & (1 << BIT[i])) != 0;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        root.setBackgroundColor(BG);
        scroll.addView(root);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 35) root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(dp(16) + bars.left, dp(20) + bars.top, dp(16) + bars.right, dp(24) + bars.bottom);
            return insets;
        });

        root.addView(text("HYAT  /  LIFE CALLS", 12, ACC, true));
        root.addView(text("مكالمات الحياة", 28, TXT, true));

        // ===== البطاقة العلوية: الحالة والتحكم السريع =====
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(16), dp(20), dp(16));
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, night ? new int[]{0xff12324D, 0xff0A5560} : new int[]{0xff10253F, 0xff087F8C});
        hg.setCornerRadius(dp(24));
        hero.setBackground(hg);
        root.addView(hero, lp(-1, -2, 0, 0, dp(8), 0, dp(12)));
        hero.addView(text("حالة التحويل", 12, 0xB3FFFFFF, false));
        heroState = text("", 28, Color.WHITE, true);
        hero.addView(heroState);
        heroSub = text("", 13, 0xDDFFFFFF, false);
        hero.addView(heroSub);
        LinearLayout hr = row(hero);
        hr.addView(mk("تفعيل الآن", 3, () -> quick(true)), lp(0, dp(52), 1, dp(4), dp(12), dp(4), 0));
        hr.addView(mk("إيقاف الآن", 4, () -> quick(false)), lp(0, dp(52), 1, dp(4), dp(12), dp(4), 0));
        heroNext = text("", 12, 0xDDFFFFFF, false);
        heroNext.setPadding(0, dp(10), 0, 0);
        hero.addView(heroNext);
        hero.addView(text("الحالة حسب آخر رد من الشبكة، وليست تأكيداً مستقلاً.", 11, 0x99FFFFFF, false));

        // ===== الرقم والشريحة =====
        LinearLayout b = card("رقم التحويل والشريحة");
        number = new EditText(this);
        number.setHint("07XXXXXXXXX");
        number.setHintTextColor(MUTED);
        number.setTextColor(TXT);
        number.setTextSize(20);
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        number.setTextDirection(View.TEXT_DIRECTION_LTR);
        number.setGravity(Gravity.CENTER);
        number.setSingleLine(true);
        number.setBackground(shape(CHIP, 12));
        number.setPadding(dp(14), dp(12), dp(14), dp(12));
        number.setText(p.getString("number", ""));
        b.addView(number, lp(-1, -2, 0, 0, dp(6), 0, 0));
        pair(b, "📇 جهات الاتصال", this::pickContact, "⭐ الأرقام المحفوظة", this::favDialog);
        sim = new Spinner(this);
        b.addView(sim, lp(-1, dp(48), 0, 0, dp(8), 0, 0));
        b.addView(mk("تحديث الشرائح والصلاحيات", 1, () -> { permissions(); loadSims(); }), lp(-1, dp(44), 0, 0, dp(4), 0, 0));

        // ===== المؤقت السريع =====
        LinearLayout t = card("⏱ مؤقت سريع");
        t.addView(text("فعّل التحويل الآن وسيُلغى تلقائياً بعد:", 13, MUTED, false));
        LinearLayout tr = row(t);
        int[] mins = {60, 120, 240, 480};
        String[] labs = {"ساعة", "ساعتان", "4 ساعات", "8 ساعات"};
        for (int i = 0; i < 4; i++) {
            final int m = mins[i];
            final String l = labs[i];
            Button bt = mk(l, 1, () -> timer(m, l));
            bt.setTextSize(13);
            tr.addView(bt, lp(0, dp(46), 1, dp(3), dp(8), dp(3), 0));
        }
        timerInfo = text("", 13, ACC, true);
        t.addView(timerInfo);
        timerStop = mk("إيقاف المؤقت وإلغاء التحويل", 2, this::stopTimer);
        t.addView(timerStop, lp(-1, dp(46), 0, 0, dp(6), 0, 0));

        // ===== الجدولة =====
        LinearLayout a = card("🗓 الجدولة التلقائية");
        enabled = new Switch(this);
        enabled.setText("تشغيل الجدولة");
        enabled.setTextColor(TXT);
        enabled.setTextSize(16);
        enabled.setChecked(p.getBoolean("enabled", false));
        enabled.setOnCheckedChangeListener((btn, on) -> {
            if (binding) return;
            if (!on) {
                sp().edit().putBoolean("enabled", false).apply();
                Planner.schedule(this);
                refresh();
                toast("تم إيقاف الجدولة. لا يُلغى التحويل الحالي؛ استخدم «إيقاف الآن».");
                return;
            }
            if (!storeSchedule()) { binding = true; btn.setChecked(false); binding = false; return; }
            applyScheduleNow();
        });
        a.addView(enabled, lp(-1, -2, 0, 0, dp(4), 0, 0));
        timing = text("", 13, MUTED, false);
        a.addView(timing);
        timeline = new Timeline(this);
        a.addView(timeline, lp(-1, dp(60), 0, 0, dp(6), 0, 0));
        rangeTv = text("", 13, MUTED, false);
        rangeTv.setGravity(Gravity.CENTER);
        a.addView(rangeTv);
        LinearLayout tb = row(a);
        tb.addView(timeBox("يبدأ التحويل", true), lp(0, -2, 1, dp(4), dp(4), dp(4), 0));
        tb.addView(timeBox("يُلغى التحويل", false), lp(0, -2, 1, dp(4), dp(4), dp(4), 0));
        labels();
        LinearLayout pr = row(a);
        Button pNight = mk("🌙 ليلاً", 1, () -> { start = 1320; end = 480; labels(); });
        Button pDay = mk("☀️ نهاراً", 1, () -> { start = 480; end = 960; labels(); });
        Button pAll = mk("كل الأيام", 1, () -> setDays(false));
        Button pNoFri = mk("بدون الجمعة", 1, () -> setDays(true));
        pr.addView(pNight, lp(0, dp(40), 1, dp(2), dp(10), dp(2), 0));
        pr.addView(pDay, lp(0, dp(40), 1, dp(2), dp(10), dp(2), 0));
        pr.addView(pAll, lp(0, dp(40), 1, dp(2), dp(10), dp(2), 0));
        pr.addView(pNoFri, lp(0, dp(40), 1, dp(2), dp(10), dp(2), 0));
        for (Button x : new Button[]{pNight, pDay, pAll, pNoFri}) x.setTextSize(11);
        a.addView(text("أيام بدء التحويل", 14, TXT, true));
        LinearLayout dr = row(a);
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            TextView d = new TextView(this);
            d.setText(DAYN[i]);
            d.setTextSize(11);
            d.setGravity(Gravity.CENTER);
            d.setOnClickListener(v -> { dayOn[idx] = !dayOn[idx]; styleDay(idx); });
            dayViews[i] = d;
            styleDay(i);
            dr.addView(d, lp(0, dp(42), 1, dp(2), dp(2), dp(2), 0));
        }
        a.addView(text("إذا كان الإلغاء صباح اليوم التالي، يُحسب ضمن فترة يوم البدء.", 12, MUTED, false));
        a.addView(mk("حفظ الجدولة", 0, this::saveSchedule), lp(-1, dp(50), 0, 0, dp(8), 0, 0));

        // ===== السجل =====
        LinearLayout lg = card("🧾 آخر العمليات");
        logView = text("", 13, MUTED, false);
        lg.addView(logView);
        pair(lg, "السجل الكامل", this::fullLog, "مسح السجل", () -> { sp().edit().remove("log").apply(); refresh(); });

        // ===== أدوات متقدمة =====
        LinearLayout ad = card("🛠 أدوات متقدمة");
        pair(ad, "فتح رمز التفعيل", () -> dial(true), "فتح رمز الإلغاء", () -> dial(false));
        pair(ad, "فحص التحويل (*#21#)", () -> openDial("*#21#"), "إلغاء كل التحويلات", () -> new AlertDialog.Builder(this).setTitle("إلغاء جميع التحويلات").setMessage("هذا الرمز قد يلغي تحويلات أخرى مثل البريد الصوتي أيضاً. هل تريد فتحه؟").setPositiveButton("فتح", (x, y) -> openDial("##002#")).setNegativeButton("رجوع", null).show());
        pair(ad, "صلاحية المواعيد الدقيقة", () -> {
            if (Build.VERSION.SDK_INT >= 31 && !Planner.exact(this)) startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            else toast("المواعيد الدقيقة متاحة");
        }, "إعدادات التطبيق والبطارية", () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        confirmSw = new Switch(this);
        confirmSw.setText("طلب تأكيد قبل كل تنفيذ يدوي");
        confirmSw.setTextColor(TXT);
        confirmSw.setTextSize(14);
        confirmSw.setChecked(p.getBoolean("confirm", true));
        confirmSw.setOnCheckedChangeListener((btn, on) -> sp().edit().putBoolean("confirm", on).apply());
        ad.addView(confirmSw, lp(-1, -2, 0, 0, dp(10), 0, 0));
        ad.addView(text("💡 يمكنك إضافة زر «تحويل المكالمات» إلى الإعدادات السريعة في الهاتف للتحكم بلمسة واحدة.", 12, MUTED, false));

        TextView foot = text("التشغيل التلقائي تجريبي: قد يمنع أندرويد أو المشغّل طلب التحويل. عند الفشل افتح الإشعار وأكمل من تطبيق الهاتف. قد تُحسب أجور للمكالمات المحوّلة. لا تُعد نتيجة الطلب إثباتاً لحالة الشبكة.\nالإصدار 2.0", 12, MUTED, false);
        root.addView(foot);
        loadSims();
        refresh();
    }

    LinearLayout timeBox(String label, boolean first) {
        LinearLayout bx = new LinearLayout(this);
        bx.setOrientation(LinearLayout.VERTICAL);
        bx.setGravity(Gravity.CENTER);
        bx.setPadding(dp(8), dp(8), dp(8), dp(10));
        bx.setBackground(shape(CHIP, 14));
        TextView l = text(label, 12, MUTED, false);
        l.setGravity(Gravity.CENTER);
        bx.addView(l);
        TextView tv = text("", 26, TXT, true);
        tv.setGravity(Gravity.CENTER);
        tv.setTextDirection(View.TEXT_DIRECTION_LTR);
        bx.addView(tv);
        if (first) startTv = tv; else endTv = tv;
        bx.setOnClickListener(v -> pick(first));
        return bx;
    }

    void styleDay(int i) {
        TextView d = dayViews[i];
        d.setBackground(shape(dayOn[i] ? ACC : CHIP, 12));
        d.setTextColor(dayOn[i] ? ONACC : TXT);
        d.setTypeface(null, dayOn[i] ? Typeface.BOLD : Typeface.NORMAL);
    }

    void setDays(boolean skipFriday) {
        for (int i = 0; i < 7; i++) { dayOn[i] = !(skipFriday && i == 6); styleDay(i); }
    }

    void pick(boolean first) {
        int v = first ? start : end;
        new TimePickerDialog(this, (view, h, m) -> {
            if (first) start = h * 60 + m; else end = h * 60 + m;
            labels();
        }, v / 60, v % 60, true).show();
    }

    void labels() {
        if (startTv == null || endTv == null) return;
        startTv.setText(fmt(start));
        endTv.setText(fmt(end));
        int d = ((end - start) % 1440 + 1440) % 1440;
        rangeTv.setText(start == end ? "حدد وقتين مختلفين" : "المدة: " + (d / 60) + " ساعة" + (d % 60 > 0 ? " و" + (d % 60) + " دقيقة" : ""));
        if (timeline != null) timeline.invalidate();
    }

    // ---------- الخط الزمني ----------
    class Timeline extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Timeline(Context c) { super(c); }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(View.MeasureSpec.getSize(w), dp(60)); }

        void seg(Canvas cv, float x0, float len, float top, float bottom, int a, int b) {
            float xa = x0 + len * a / 1440f, xb = x0 + len * b / 1440f, r = (bottom - top) / 2;
            cv.drawRoundRect(xa, top, Math.max(xb, xa + 2), bottom, r, r, paint);
        }

        @Override protected void onDraw(Canvas cv) {
            float x0 = dp(6), len = getWidth() - 2 * x0, top = dp(8), bottom = dp(30);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(CHIP);
            cv.drawRoundRect(x0, top, x0 + len, bottom, dp(11), dp(11), paint);
            paint.setColor(ACC);
            if (start < end) seg(cv, x0, len, top, bottom, start, end);
            else if (start > end) { seg(cv, x0, len, top, bottom, start, 1440); seg(cv, x0, len, top, bottom, 0, end); }
            paint.setColor(MUTED);
            paint.setTextSize(dp(11));
            String[] hrs = {"00", "06", "12", "18", "24"};
            for (int i = 0; i < 5; i++) {
                float x = x0 + len * i / 4f;
                paint.setTextAlign(i == 0 ? Paint.Align.LEFT : i == 4 ? Paint.Align.RIGHT : Paint.Align.CENTER);
                cv.drawText(hrs[i], x, dp(48), paint);
            }
        }
    }

    // ---------- الشرائح ----------
    void loadSims() {
        if (sim == null) return;
        int selected = sp().getInt("sim", -1);
        if (sim.getSelectedItemPosition() >= 0 && sim.getSelectedItemPosition() < sims.size()) selected = sims.get(sim.getSelectedItemPosition()).getSubscriptionId();
        sims.clear();
        try {
            if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                List<SubscriptionInfo> all = getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList();
                if (all != null) sims.addAll(all);
            }
        } catch (RuntimeException ignored) { }
        List<String> names = new ArrayList<>();
        int index = 0;
        for (int j = 0; j < sims.size(); j++) {
            SubscriptionInfo info = sims.get(j);
            names.add("SIM " + (info.getSimSlotIndex() + 1) + " — " + info.getCarrierName());
            if (info.getSubscriptionId() == selected) index = j;
        }
        if (names.isEmpty()) names.add("لا توجد شريحة متاحة");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sim.setAdapter(adapter);
        sim.setSelection(index);
    }

    // ---------- الرقم ----------
    String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) {
            int digit = Character.digit(ch, 10);
            if (digit >= 0) b.append(digit);
            else if (ch == '+' && b.length() == 0) b.append('+');
        }
        return b.toString();
    }

    String normalized() { return clean(number.getText().toString()); }

    void pickContact() {
        try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 77); }
        catch (RuntimeException e) { toast("تعذر فتح جهات الاتصال"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 77 || res != RESULT_OK || data == null || data.getData() == null) return;
        try (Cursor cur = getContentResolver().query(data.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null) number.setText(clean(n));
            }
        } catch (RuntimeException e) { toast("تعذر قراءة الرقم المختار"); }
    }

    List<String[]> favs() {
        List<String[]> out = new ArrayList<>();
        String raw = sp().getString("fav", "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            String[] parts = line.split("\\|", 2);
            if (parts.length == 2) out.add(parts);
        }
        return out;
    }

    void saveFavs(List<String[]> list) {
        StringBuilder b = new StringBuilder();
        for (String[] e : list) { if (b.length() > 0) b.append('\n'); b.append(e[0]).append('|').append(e[1]); }
        sp().edit().putString("fav", b.toString()).apply();
    }

    void favDialog() {
        final List<String[]> f = favs();
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle("الأرقام المحفوظة");
        if (f.isEmpty()) {
            d.setMessage("لا توجد أرقام محفوظة. اكتب رقماً ثم اضغط «حفظ الرقم الحالي».");
        } else {
            String[] items = new String[f.size()];
            for (int i = 0; i < items.length; i++) items[i] = f.get(i)[0] + "   \u200E" + f.get(i)[1];
            d.setItems(items, (x, w) -> favPick(f.get(w)));
        }
        d.setPositiveButton("حفظ الرقم الحالي", (x, w) -> favSave()).setNegativeButton("رجوع", null).show();
    }

    void favPick(final String[] e) {
        new AlertDialog.Builder(this).setTitle(e[0]).setMessage("\u200E" + e[1])
            .setPositiveButton("استخدام", (x, w) -> number.setText(e[1]))
            .setNeutralButton("حذف", (x, w) -> {
                List<String[]> f = favs();
                List<String[]> keep = new ArrayList<>();
                for (String[] it : f) if (!it[1].equals(e[1])) keep.add(it);
                saveFavs(keep);
                toast("تم الحذف");
            })
            .setNegativeButton("رجوع", null).show();
    }

    void favSave() {
        final String n = normalized();
        if (!Forwarder.valid(n)) { toast("أدخل رقم هاتف صالحاً أولاً"); return; }
        final EditText nameEt = new EditText(this);
        nameEt.setHint("اسم مختصر (مثال: رقمي الثاني)");
        nameEt.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("حفظ الرقم").setView(nameEt)
            .setPositiveButton("حفظ", (x, w) -> {
                String nm = nameEt.getText().toString().trim().replace('|', ' ').replace('\n', ' ');
                if (nm.isEmpty()) nm = n;
                List<String[]> keep = new ArrayList<>();
                for (String[] it : favs()) if (!it[1].equals(n)) keep.add(it);
                keep.add(new String[]{nm, n});
                saveFavs(keep);
                toast("تم حفظ الرقم");
            })
            .setNegativeButton("رجوع", null).show();
    }

    // ---------- الحفظ والتنفيذ ----------
    boolean saveBasics(boolean needNumber) {
        String n = normalized();
        if (needNumber && !Forwarder.valid(n)) { toast("أدخل رقم هاتف صالحاً"); return false; }
        int idx = sim.getSelectedItemPosition();
        if (idx < 0 || idx >= sims.size()) { toast("اختر شريحة صالحة وامنح الصلاحيات"); return false; }
        SharedPreferences.Editor e = sp().edit().putInt("sim", sims.get(idx).getSubscriptionId());
        if (Forwarder.valid(n)) e.putString("number", n);
        e.apply();
        return true;
    }

    boolean storeSchedule() {
        if (!saveBasics(true)) return false;
        int mask = 0;
        for (int i = 0; i < 7; i++) if (dayOn[i]) mask |= 1 << BIT[i];
        if (start == end || mask == 0) { toast("حدد وقتين مختلفين ويوماً واحداً على الأقل"); return false; }
        sp().edit().putInt("start", start).putInt("end", end).putInt("days", mask).putBoolean("enabled", enabled.isChecked()).apply();
        Planner.schedule(this);
        refresh();
        return true;
    }

    void saveSchedule() {
        if (!storeSchedule()) return;
        toast("تم حفظ الجدولة");
        if (enabled.isChecked()) applyScheduleNow();
    }

    void applyScheduleNow() {
        if (Planner.timerActive(this)) { toast("المؤقت السريع نشط؛ ستُطبّق الجدولة بعد انتهائه."); return; }
        attempt(Planner.active(this, ZonedDateTime.now()));
        if (!Planner.exact(this) && Build.VERSION.SDK_INT >= 31)
            new AlertDialog.Builder(this).setTitle("دقة المواعيد").setMessage("اسمح بالمواعيد الدقيقة حتى لا يتأخر التنفيذ.")
                .setPositiveButton("الإعدادات", (d, w) -> startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("لاحقاً", null).show();
    }

    void quick(boolean on) { if (saveBasics(on)) attempt(on); }

    void execute(boolean on) {
        busy = true;
        refresh();
        Forwarder.run(this, on, () -> runOnUiThread(() -> { busy = false; refresh(); }));
    }

    void confirmDo(String title, String msg, Runnable go) {
        if (!sp().getBoolean("confirm", true)) { go.run(); return; }
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("تنفيذ", (d, w) -> go.run()).setNegativeButton("رجوع", null).show();
    }

    void attempt(boolean on) {
        confirmDo(on ? "تفعيل التحويل" : "إلغاء التحويل",
            on ? "سيُرسل طلب تحويل جميع المكالمات للرقم المحدد على الشريحة المختارة. قد تترتب أجور اتصال." : "سيُرسل طلب إلغاء التحويل غير المشروط على الشريحة المختارة.",
            () -> execute(on));
    }

    void timer(int minutes, String label) {
        if (!saveBasics(true)) return;
        confirmDo("مؤقت التحويل", "سيُفعَّل التحويل الآن لمدة " + label + " ثم يُلغى تلقائياً. قد تترتب أجور اتصال.", () -> {
            Planner.startTimer(this, minutes);
            execute(true);
        });
    }

    void stopTimer() {
        confirmDo("إيقاف المؤقت", "سيُوقف المؤقت وسيُرسل الآن طلب مطابقة الحالة المطلوبة حسب الجدولة (إلغاء التحويل إن لم تكن هناك فترة نشطة).", () -> {
            Planner.clearTimer(this);
            execute(Planner.targetState(this));
        });
    }

    void dial(boolean on) {
        String n = normalized();
        if (on && !Forwarder.valid(n)) { toast("أدخل رقم هاتف صالحاً"); return; }
        openDial(on ? "*21*" + n + "#" : "##21#");
    }

    void openDial(String code) {
        try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", code, null))); toast("اختر شريحة آسياسيل واضغط اتصال"); }
        catch (RuntimeException e) { toast("تعذر فتح الهاتف. الرمز: " + code); }
    }

    void handleNotification() {
        Intent i = getIntent();
        if (i != null && i.getBooleanExtra("manual", false)) {
            final boolean on = i.getBooleanExtra("on", false);
            i.removeExtra("manual");
            new AlertDialog.Builder(this).setTitle("تنفيذ يدوي").setMessage("تعذر تنفيذ الطلب تلقائياً أو تأكيده. هل تريد فتح الرمز في تطبيق الهاتف؟")
                .setPositiveButton("فتح الهاتف", (d, w) -> dial(on)).setNegativeButton("رجوع", null).show();
        }
    }

    // ---------- السجل ----------
    String fmtLog(String line) {
        try {
            String[] x = line.split("\\|", 4);
            long ts = Long.parseLong(x[0]);
            String icon = x[2].equals("0") ? "✅" : x[2].equals("1") ? "⚠️" : "❌";
            return icon + " " + (x[1].equals("1") ? "تفعيل" : "إلغاء") + " • " + when(ts) + "\n" + x[3];
        } catch (RuntimeException e) { return line; }
    }

    void fullLog() {
        String raw = sp().getString("log", "");
        if (raw.isEmpty()) { toast("السجل فارغ"); return; }
        StringBuilder sb = new StringBuilder();
        for (String l : raw.split("\n")) sb.append(fmtLog(l)).append("\n\n");
        new AlertDialog.Builder(this).setTitle("سجل العمليات").setMessage(sb.toString().trim()).setPositiveButton("إغلاق", null).show();
    }

    // ---------- التحديث ----------
    void refresh() {
        if (heroState == null) return;
        SharedPreferences p = sp();
        int st = p.getInt("state", -1);
        heroState.setText(busy ? "جارٍ إرسال الطلب…" : st == 1 ? "التحويل مفعّل" : st == 0 ? "التحويل متوقف" : "الحالة غير معروفة");
        String n = p.getString("number", "");
        long lt = p.getLong("lastTime", 0);
        String last = p.getString("last", "");
        int nl = last.indexOf('\n');
        String title = nl >= 0 ? last.substring(0, nl) : last;
        String sub = n.isEmpty() ? "حدّد رقم التحويل أولاً" : "إلى الرقم \u200E" + n;
        if (lt > 0) sub += "\nآخر طلب: " + title + " • " + when(lt);
        heroSub.setText(sub);

        String next;
        if (Planner.timerActive(this)) next = "⏱ المؤقت نشط حتى " + hm(Planner.timerEnd(this));
        else if (Planner.enabled(this)) { long nx = Planner.next(this); next = nx > 0 ? "⏰ الحدث القادم: " + when(nx) : "⏰ لا توجد مواعيد نشطة"; }
        else next = "الجدولة متوقفة";
        heroNext.setText(next);

        if (Planner.timerActive(this)) {
            long mins = (Planner.timerEnd(this) - System.currentTimeMillis() + 59999) / 60000;
            timerInfo.setText("ينتهي الساعة " + hm(Planner.timerEnd(this)) + " (متبقي " + (mins >= 60 ? (mins / 60) + " س " + (mins % 60) + " د" : mins + " د") + ")");
            timerStop.setVisibility(View.VISIBLE);
        } else {
            timerInfo.setText("");
            timerStop.setVisibility(View.GONE);
        }

        boolean en = Planner.enabled(this);
        long nx = en ? Planner.next(this) : 0;
        timing.setText((en ? "الجدولة مفعلة" : "الجدولة متوقفة") + (nx > 0 ? " • القادم: " + when(nx) : "") + (Planner.exact(this) ? "" : "\nقد تتأخر المواعيد: امنح صلاحية التنبيه الدقيق"));
        binding = true;
        enabled.setChecked(en);
        binding = false;

        String raw = p.getString("log", "");
        if (raw.isEmpty()) logView.setText("لا توجد عمليات بعد");
        else {
            StringBuilder sb = new StringBuilder();
            String[] lines = raw.split("\n");
            for (int i = 0; i < Math.min(4, lines.length); i++) { if (i > 0) sb.append("\n\n"); sb.append(fmtLog(lines[i])); }
            logView.setText(sb.toString());
        }
    }
}
