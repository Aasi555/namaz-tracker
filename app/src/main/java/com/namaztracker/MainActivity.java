package com.namaztracker;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int BG=0xff101c19, PANEL=0xff20342d, GREEN=0xff81d4ad, TEXT=0xfff0f7f2, MUTED=0xffb1c7bc;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Store store;
    private LocalDate day=LocalDate.now(), lastToday=day;
    private LinearLayout root, startPanel, sessionPanel, dashboard, history;
    private TextView counter, sessionTitle, state, elapsed, dateLabel, summary, streak, angleLabel;
    private Spinner prayer, target, mode;
    private SeekBar sensitivity;
    private Switch vibrate;
    private Button resumeMotion, pauseMotion;
    private String lastRender="";
    private final Runnable ticker=new Runnable(){public void run(){refresh(); handler.postDelayed(this,400);}};
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); store=new Store(this);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        root=column(); root.setPadding(dp(18),dp(16),dp(18),dp(24));
        scroll.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom()); return insets.consumeSystemWindowInsets();});
        scroll.addView(root); setContentView(scroll); scroll.requestApplyInsets();
        addText(root,"NAMAZ  /  PERSONAL TRACKER",12,GREEN,true);
        addText(root,"My prayers",32,TEXT,true);
        addText(root,"Private • offline • no account",14,MUTED,false);
        dashboard=panel(root); summary=addText(dashboard,"",28,GREEN,true); streak=addText(dashboard,"",13,MUTED,false);
        LinearLayout nav=row(); dashboard.addView(nav);
        nav.addView(button("‹",()->{day=day.minusDays(1); refreshDashboard();}),new LinearLayout.LayoutParams(dp(54),dp(48)));
        dateLabel=label("",15,TEXT,true); dateLabel.setGravity(Gravity.CENTER); nav.addView(dateLabel,new LinearLayout.LayoutParams(0,dp(48),1));
        nav.addView(button("›",()->{if(day.isBefore(LocalDate.now()))day=day.plusDays(1); refreshDashboard();}),new LinearLayout.LayoutParams(dp(54),dp(48)));
        dashboard.addView(button("Today",()->{day=LocalDate.now(); refreshDashboard();}));
        history=column(); dashboard.addView(history);
        startPanel=panel(root); addText(startPanel,"Start a prayer",22,TEXT,true);
        prayer=spinner(startPanel,Store.PRAYERS); target=spinner(startPanel,new String[]{"1","2","3","4","5","6","7","8"});
        prayer.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int i,long id){target.setSelection(Store.TARGETS[i]-1); target.setEnabled(i==5);}
            public void onNothingSelected(AdapterView<?> p){} });
        addText(startPanel,"Tracking mode",14,MUTED,true);
        mode=spinner(startPanel,new String[]{"Sequence","Simple","Manual"});
        addText(startPanel,"Sequence: estimates Ruku and skips two possible Sajdah cycles. Simple: counts every sustained bow. Manual: no sensor.",13,MUTED,false);
        angleLabel=addText(startPanel,"Bow threshold: 45°",14,TEXT,true);
        sensitivity=new SeekBar(this); sensitivity.setMax(40); sensitivity.setProgress(15); startPanel.addView(sensitivity);
        sensitivity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean u){angleLabel.setText("Bow threshold: "+(p+30)+"°");} public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){} });
        vibrate=new Switch(this); vibrate.setText("Vibrate at target (optional)"); vibrate.setTextColor(TEXT); vibrate.setChecked(false); startPanel.addView(vibrate);
        addText(startPanel,"Use a snug upper-body pocket. Allow 5 seconds to place the phone, then stay upright and still for 2 seconds before beginning. Test outside prayer first.",13,MUTED,false);
        startPanel.addView(button("Start tracking",this::startSession));
        sessionPanel=panel(root); sessionTitle=addText(sessionPanel,"",20,TEXT,true);
        counter=addText(sessionPanel,"0 / 4",52,GREEN,true); counter.setGravity(Gravity.CENTER);
        state=addText(sessionPanel,"",15,TEXT,false); state.setGravity(Gravity.CENTER);
        elapsed=addText(sessionPanel,"",13,MUTED,false); elapsed.setGravity(Gravity.CENTER);
        LinearLayout corrections=row(); sessionPanel.addView(corrections);
        corrections.addView(button("−1",()->{store.adjust(-1);refresh();}),new LinearLayout.LayoutParams(0,dp(52),1));
        corrections.addView(button("+1 Ruku",()->{store.adjust(1);refresh();}),new LinearLayout.LayoutParams(0,dp(52),1));
        resumeMotion=button("Resume / recalibrate motion",this::launchMotion); sessionPanel.addView(resumeMotion);
        pauseMotion=button("Pause motion",()->{stopMotion();store.status("Motion paused — resume or count manually");refresh();});sessionPanel.addView(pauseMotion);
        sessionPanel.addView(button("Finish & review",this::finishDialog));
        sessionPanel.addView(button("Discard session",()->new AlertDialog.Builder(this).setTitle("Discard unsaved session?").setNegativeButton("Keep",null).setPositiveButton("Discard",(d,w)->{store.discard(); stopMotion(); refresh();}).show()));
        // Keep the live counter and start controls above potentially long history.
        root.removeView(sessionPanel); root.addView(sessionPanel,3);
        root.removeView(startPanel); root.addView(startPanel,4);
        LinearLayout tools=panel(root); addText(tools,"Your records",20,TEXT,true);
        tools.addView(button("Export all history as CSV",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"namaz-history.csv");startActivityForResult(i,71);}));
        addText(tools,"Counts are estimates, not proof that a prayer is complete. Only your confirmation marks a prayer as completed. Manual logging works without carrying a phone.",13,MUTED,false);
        refreshDashboard(); refresh();
    }
    @Override protected void onResume(){super.onResume(); handler.removeCallbacks(ticker); handler.post(ticker);}
    @Override protected void onPause(){handler.removeCallbacks(ticker);super.onPause();}
    private void startSession(){
        if(store.active())return;
        int p=prayer.getSelectedItemPosition(); int t=p==5?target.getSelectedItemPosition()+1:Store.TARGETS[p];
        String m=mode.getSelectedItem().toString();
        store.start(p,t,m,sensitivity.getProgress()+30,vibrate.isChecked()); day=LocalDate.now();
        if(!m.equals("Manual")){
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},33);}else launchMotion();
        } refresh();
    }
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){super.onRequestPermissionsResult(req,permissions,results);if(req==33 && store.active()&&!"Manual".equals(store.mode()))launchMotion();}
    private void launchMotion(){
        if(!store.active() || "Manual".equals(store.mode()) || TrackingService.running)return;
        try { store.status("Starting motion sensor…"); startForegroundService(new Intent(this,TrackingService.class)); }
        catch(RuntimeException e){store.status("Motion unavailable — use manual count");} refresh();
    }
    private void stopMotion(){stopService(new Intent(this,TrackingService.class));}
    private void finishDialog(){
        stopMotion(); store.status("Review paused — resume if needed");
        String info="Recorded Ruku: "+store.count()+" / "+store.target()+". Confirm only if you actually completed the prayer.";
        new AlertDialog.Builder(this).setTitle("Review "+Store.PRAYERS[store.prayer()]).setMessage(info)
          .setPositiveButton("Confirm completed",(d,w)->{store.finish(true);refresh();})
          .setNeutralButton("Save incomplete",(d,w)->{store.finish(false);refresh();})
          .setNegativeButton("Keep counting",(d,w)->refresh()).show();
    }
    private void refresh(){
        LocalDate now=LocalDate.now(); if(!now.equals(lastToday)){if(day.equals(lastToday))day=now;lastToday=now;lastRender="";}
        boolean active=store.active(); startPanel.setVisibility(active?View.GONE:View.VISIBLE);sessionPanel.setVisibility(active?View.VISIBLE:View.GONE);
        if(active){
            sessionTitle.setText(Store.PRAYERS[store.prayer()]+"  /  "+store.mode()); counter.setText(store.count()+" / "+store.target());
            boolean manual="Manual".equals(store.mode());
            String status=store.status(); if(!manual&&!TrackingService.running)status+=" • motion not running";
            state.setText(status); long seconds=Math.max(0,(System.currentTimeMillis()-store.started())/1000);
            elapsed.setText(String.format(Locale.US,"%02d:%02d  •  %d sensor counts",seconds/60,seconds%60,store.detected()));
            resumeMotion.setVisibility(!manual&&!TrackingService.running?View.VISIBLE:View.GONE);
            pauseMotion.setVisibility(!manual&&TrackingService.running?View.VISIBLE:View.GONE);
        }
        String key=day+"|"+store.p.getString("logs","[]");if(!key.equals(lastRender))refreshDashboard();
    }
    private void refreshDashboard(){
        Set<Integer> done=store.completed(day); summary.setText(done.size()+" / 5 prayers confirmed");
        int rakats=0;for(int k:done)rakats+=Store.TARGETS[k];
        streak.setText(rakats+" / 17 Fard Rakats confirmed  •  "+store.streak()+"-day complete streak");
        dateLabel.setText(day.equals(LocalDate.now())?"Today · "+day.format(DateTimeFormatter.ofPattern("dd MMM")):day.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy")));
        history.removeAllViews();
        for(int i=0;i<5;i++){
            final int p=i; boolean yes=done.contains(i); LinearLayout r=row(); history.addView(r);
            TextView l=label((yes?"✓  ":"○  ")+Store.PRAYERS[i]+"  ·  "+Store.TARGETS[i]+" Rakat",16,yes?GREEN:TEXT,true);
            r.addView(l,new LinearLayout.LayoutParams(0,dp(48),1)); l.setGravity(Gravity.CENTER_VERTICAL);
            Button b=button(yes?"Done":"Log",()->{if(!yes)new AlertDialog.Builder(this).setTitle("Log "+Store.PRAYERS[p]+"?").setMessage("Confirm this prayer was completed on "+day+".").setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,w)->{store.manualLog(day,p);refreshDashboard();}).show();});b.setEnabled(!yes);r.addView(b,new LinearLayout.LayoutParams(dp(84),dp(48)));
        }
        java.util.List<JSONObject> logs=store.day(day); addText(history,"Session history · "+logs.size(),15,MUTED,true);
        if(logs.isEmpty())addText(history,"No sessions logged for this date.",13,MUTED,false);
        for(JSONObject j:logs){
            int k=j.optInt("prayer",5); if(k<0||k>=Store.PRAYERS.length)continue;
            String m=j.optString("mode"); long duration=Math.max(0,(j.optLong("end")-j.optLong("start"))/1000);
            String time=Instant.ofEpochMilli(j.optLong("start")).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"));
            LinearLayout r=row();history.addView(r);TextView l=label(Store.PRAYERS[k]+" · "+(j.optBoolean("complete")?"Confirmed":"Incomplete")+"\n"+(m.equals("Manual log")?"Manually logged":time+" · "+j.optInt("count")+"/"+j.optInt("target")+" Ruku · "+duration/60+"m "+duration%60+"s"),14,TEXT,false);
            r.addView(l,new LinearLayout.LayoutParams(0,-2,1)); r.addView(button("Delete",()->new AlertDialog.Builder(this).setTitle("Delete this record?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{store.remove(j);refreshDashboard();}).show()),new LinearLayout.LayoutParams(dp(88),dp(48)));
        }
        lastRender=day+"|"+store.p.getString("logs","[]");
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==71&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IllegalStateException();out.write(store.csv().getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"History exported",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_LONG).show();}}}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout panel(LinearLayout parent){LinearLayout l=column();GradientDrawable g=new GradientDrawable();g.setColor(PANEL);g.setCornerRadius(dp(18));l.setBackground(g);l.setPadding(dp(16),dp(12),dp(16),dp(12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(14);parent.addView(l,p);return l;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(4),0,dp(4));return t;}
    private TextView addText(LinearLayout parent,String s,int size,int color,boolean bold){TextView t=label(s,size,color,bold);parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(GREEN);b.setOnClickListener(v->action.run());return b;}
    private Spinner spinner(LinearLayout parent,String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);parent.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));return s;}
}
