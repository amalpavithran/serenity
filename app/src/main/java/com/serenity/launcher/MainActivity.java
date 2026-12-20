package com.serenity.launcher;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG = 0xff171717, FG = 0xffeeeeee, MUTED = 0xffaaaaaa;
    private Rules rules;
    private LinearLayout root;
    private String screen = "home";
    private TextView clock, date;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, ResolveInfo> apps = new LinkedHashMap<>();
    private final Runnable updateClock = new Runnable() {
        public void run() {
            if (screen.equals("home") && clock != null) {
                LocalDateTime now = LocalDateTime.now();
                clock.setText(now.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.is24HourFormat(MainActivity.this) ? "HH:mm" : "h:mm")));
                date.setText(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")));
            }
            handler.postDelayed(this, 1000);
        }
    };
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        rules = new Rules(this);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        home();
    }
    @Override protected void onResume() {
        super.onResume();
        loadApps();
        if (screen.equals("home")) home();
        else if (screen.equals("settings")) settings();
        handler.removeCallbacks(updateClock);
        handler.post(updateClock);
    }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(updateClock); }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); home(); }
    private void goBack() { if (!screen.equals("home")) home(); }
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { goBack(); }
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private void loadApps() {
        List<ResolveInfo> found = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        found.sort(Comparator.comparing(a -> a.loadLabel(getPackageManager()).toString(), String.CASE_INSENSITIVE_ORDER));
        apps.clear();
        for (ResolveInfo app : found) if (!app.activityInfo.packageName.equals(getPackageName())) apps.putIfAbsent(app.activityInfo.packageName, app);
    }
    private String label(String pkg) {
        ResolveInfo app = apps.get(pkg);
        return app == null ? pkg : app.loadLabel(getPackageManager()).toString();
    }
    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        return view;
    }
    private TextView action(String label, Runnable run) {
        TextView view = text(label, 17, FG);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(52));
        android.util.TypedValue selectable = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, selectable, true);
        view.setBackgroundResource(selectable.resourceId);
        view.setOnClickListener(v -> run.run());
        return view;
    }
    private void page(String name) {
        screen = name;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28),dp(16),dp(28),dp(14));
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(dp(28)+bars.left,dp(16)+bars.top,dp(28)+bars.right,dp(14)+bars.bottom);
            return insets;
        });
        setContentView(root);
    }
    private void spacer(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1,dp(height))); }
    private void line(LinearLayout parent) {
        View divider = new View(this); divider.setBackgroundColor(0xff353535);
        parent.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private void header(String title) {
        root.addView(action("‹  Home", this::home));
        spacer(root,12);
        root.addView(text(title,36,FG));
        spacer(root,12);
    }
    private LinearLayout scroll(LinearLayout parent) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        return list;
    }
    private void home() {
        page("home");
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("serenity",20,FG); brand.setLetterSpacing(.06f);
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(action("Settings",this::settings));
        root.addView(top);
        spacer(root,28);
        clock = text("",68,FG); clock.setTypeface(android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL));
        date = text("",16,MUTED);
        root.addView(clock); root.addView(date);
        LocalDateTime now = LocalDateTime.now();
        clock.setText(now.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm")));
        date.setText(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")));
        spacer(root,30);
        LinearLayout list = scroll(root);
        List<String> favorites = rules.favorites();
        for (String pkg : favorites) if (apps.containsKey(pkg)) {
            TextView row = action(label(pkg)+(rules.blocked(pkg) ? "  ·  Restricted" : ""), () -> launch(pkg));
            row.setTextSize(25);
            row.setMinHeight(dp(64));
            row.setOnLongClickListener(v -> { options(pkg); return true; });
            list.addView(row);
        }
        list.addView(action("+  Add favorite", () -> drawer(true)));
        line(root);
        root.addView(action("All apps                                   ›", () -> drawer(false)));
    }
    private void drawer(boolean choosing) {
        loadApps();
        page("drawer"); header(choosing ? "Add a favorite" : "All apps");
        EditText search = new EditText(this);
        search.setSingleLine(true); search.setTextSize(18); search.setHint("Search apps");
        search.setTextColor(FG); search.setHintTextColor(MUTED);
        root.addView(search);
        LinearLayout list = scroll(root);
        Runnable populate = () -> {
            list.removeAllViews();
            String filter = search.getText().toString().toLowerCase(Locale.ROOT);
            for (String pkg : apps.keySet()) {
                if (choosing && rules.favorites().contains(pkg)) continue;
                if (!label(pkg).toLowerCase(Locale.ROOT).contains(filter)) continue;
                LinearLayout row = new LinearLayout(this);
                TextView title = action(label(pkg)+(rules.blocked(pkg) ? "  ·  Restricted" : ""), () -> {
                    if (choosing) { pin(pkg); home(); } else launch(pkg);
                });
                title.setOnLongClickListener(v -> { options(pkg); return true; });
                row.addView(title,new LinearLayout.LayoutParams(0,dp(58),1));
                if (!choosing) {
                    TextView more = action("•••", () -> options(pkg));
                    more.setContentDescription("Options for "+label(pkg));
                    more.setGravity(Gravity.CENTER);
                    row.addView(more,new LinearLayout.LayoutParams(dp(48),dp(58)));
                }
                list.addView(row);
            }
            if (list.getChildCount()==0) list.addView(text("No matching apps",16,MUTED));
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a) {}
            public void onTextChanged(CharSequence s,int st,int b,int c) { populate.run(); }
            public void afterTextChanged(Editable e) {}
        });
        root.setFocusableInTouchMode(true); root.requestFocus();
        populate.run();
    }
    private void hideKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
    }
    private void pin(String pkg) {
        List<String> favorites = rules.favorites();
        if (favorites.size() >= 8) { Toast.makeText(this,"Up to eight favorites",Toast.LENGTH_SHORT).show(); return; }
        if (!favorites.contains(pkg)) { favorites.add(pkg); rules.saveFavorites(favorites); }
        hideKeyboard();
    }
    private void options(String pkg) {
        List<String> favorites = rules.favorites();
        boolean pinned = favorites.contains(pkg);
        ArrayList<String> items = new ArrayList<>();
        items.add(pinned ? "Remove from favorites" : "Add to favorites");
        items.add("App restriction");
        if (pinned) { items.add("Move up"); items.add("Move down"); }
        new AlertDialog.Builder(this).setTitle(label(pkg)).setItems(items.toArray(new String[0]),(d,which) -> {
            if (which == 0) {
                if (pinned) { favorites.remove(pkg); rules.saveFavorites(favorites); } else pin(pkg);
                home();
            } else if (which==1) editRule(pkg);
            else {
                int index = favorites.indexOf(pkg), next = index + (which==2 ? -1 : 1);
                if (next>=0 && next<favorites.size()) { Collections.swap(favorites,index,next); rules.saveFavorites(favorites); }
                home();
            }
        }).show();
    }
    private void launch(String pkg) {
        hideKeyboard();
        if (rules.blocked(pkg)) {
            new AlertDialog.Builder(this).setTitle("Time to pause").setMessage(label(pkg)+" is currently restricted.\n"+rules.get(pkg).summary()).setPositiveButton("Return home",(d,w)->home()).setNegativeButton("Close",null).show();
            return;
        }
        ResolveInfo app = apps.get(pkg);
        if (app == null) return;
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(new ComponentName(pkg, app.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        home();
        try { startActivity(intent); } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();
        }
    }
    private boolean enforcementEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        for (String name : enabled.split(":")) {
            if (new ComponentName(this,FocusService.class).equals(ComponentName.unflattenFromString(name))) return true;
        }
        return false;
    }
    private void settings() {
        page("settings"); header("Settings");
        LinearLayout list = scroll(root);
        RoleManager role = getSystemService(RoleManager.class);
        list.addView(text("HOME SCREEN",13,MUTED));
        list.addView(action(role.isRoleHeld(RoleManager.ROLE_HOME) ? "Serenity is your default launcher" : "Set as default launcher", () -> startActivityForResult(role.createRequestRoleIntent(RoleManager.ROLE_HOME),1)));
        spacer(list,20); line(list); spacer(list,20);
        list.addView(text("APP RESTRICTIONS",13,MUTED));
        list.addView(action(enforcementEnabled() ? "Cross-app enforcement is enabled" : "Enable cross-app enforcement", () -> {
            new AlertDialog.Builder(this).setTitle("App restrictions").setMessage(getString(com.serenity.launcher.R.string.service_description)+"\n\nEnable Serenity in Android Accessibility settings.").setPositiveButton("Open settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Cancel",null).show();
        }));
        list.addView(text("Restrictions apply from Serenity immediately. Enable cross-app enforcement to also cover notifications, recent apps and links.",15,MUTED));
        spacer(list,18);
        list.addView(action("Manage restrictions  ›",this::restrictions));
    }
    private void restrictions() {
        loadApps();
        page("restrictions"); header("App restrictions");
        LinearLayout list = scroll(root);
        for (String pkg : apps.keySet()) {
            if (pkg.equals("com.android.settings")) continue;
            list.addView(action(label(pkg)+"\n"+rules.get(pkg).summary(), () -> editRule(pkg)));
            line(list);
        }
    }
    private void editRule(String pkg) {
        if (pkg.equals("com.android.settings")) { Toast.makeText(this,"Android Settings remains available",Toast.LENGTH_SHORT).show(); return; }
        hideKeyboard();
        Rules.Rule previous = rules.get(pkg);
        page("rule"); header(label(pkg));
        LinearLayout list = scroll(root);
        list.addView(text("Restriction",15,MUTED));
        RadioGroup modes = new RadioGroup(this);
        String[] names = {"Unrestricted","Always blocked","Scheduled block"};
        int[] modeIds = new int[names.length];
        for (int i=0;i<names.length;i++) {
            modeIds[i] = View.generateViewId();
            RadioButton button = new RadioButton(this); button.setId(modeIds[i]); button.setText(names[i]); button.setTextSize(17);
            modes.addView(button); button.setMinHeight(dp(48));
        }
        modes.check(modeIds[previous.mode()]); list.addView(modes);
        LinearLayout schedule = new LinearLayout(this); schedule.setOrientation(LinearLayout.VERTICAL); list.addView(schedule);
        spacer(schedule,16);
        schedule.addView(text("BLOCK ON",13,MUTED));
        CheckBox[] days = new CheckBox[7];
        String[] weekdays = {"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
        for (int i=0;i<7;i++) {
            days[i] = new CheckBox(this); days[i].setText(weekdays[i]); days[i].setChecked((previous.days()&(1<<i))!=0); schedule.addView(days[i]);
        }
        int[] times = {previous.start(),previous.end()};
        for (int i=0;i<2;i++) {
            int index=i;
            String prefix=i==0?"From  ":"Until  ";
            TextView time = action(prefix+Rules.time(times[i]),()->{});
            time.setOnClickListener(v -> new TimePickerDialog(this,(picker,h,m)->{
                times[index]=h*60+m; time.setText(prefix+Rules.time(times[index]));
            },times[index]/60,times[index]%60,true).show());
            schedule.addView(time);
        }
        schedule.addView(text("An end time before the start continues into the next day. Equal times block the entire selected day.",14,MUTED));
        schedule.setVisibility(previous.mode()==2 ? View.VISIBLE : View.GONE);
        modes.setOnCheckedChangeListener((group,id)->schedule.setVisibility(id==modeIds[2]?View.VISIBLE:View.GONE));
        line(root);
        root.addView(action("Save restriction",()->{
            int mask=0;
            for (int i=0;i<7;i++) if(days[i].isChecked()) mask|=1<<i;
            int mode=0;
            for (int i=0;i<modeIds.length;i++) if (modes.getCheckedRadioButtonId()==modeIds[i]) mode=i;
            if (mode==2 && mask==0) { Toast.makeText(this,"Select at least one day",Toast.LENGTH_SHORT).show(); return; }
            rules.set(pkg,new Rules.Rule(mode,mask,times[0],times[1]));
            restrictions();
        }));
    }
}
