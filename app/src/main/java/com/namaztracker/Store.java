package com.namaztracker;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Store {
    static final String[] PRAYERS = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha", "Extra / Nafl"};
    static final int[] TARGETS = {2,4,4,3,4,2};
    final SharedPreferences p;
    Store(Context c) { p = c.getSharedPreferences("namaz_local", Context.MODE_PRIVATE); }
    boolean active() { return p.getBoolean("active", false); }
    int count() { return Math.max(0, detected() + p.getInt("adjust",0)); }
    int detected() { return p.getInt("detected",0); }
    int target() { return p.getInt("target",2); }
    int prayer() { return p.getInt("prayer",0); }
    long started() { return p.getLong("start",0); }
    String status() { return p.getString("status","Ready"); }
    String mode() { return p.getString("mode","Sequence"); }
    int threshold() { return p.getInt("threshold",45); }
    boolean vibration() { return p.getBoolean("vibrate",false); }
    boolean alerted() { return p.getBoolean("alerted",false); }
    void start(int prayer, int target, String mode, int threshold, boolean vibration) {
        p.edit().putBoolean("active",true).putInt("prayer",prayer).putInt("target",target)
            .putInt("detected",0).putInt("adjust",0).putLong("start",System.currentTimeMillis())
            .putString("date",LocalDate.now().toString()).putString("mode",mode)
            .putInt("threshold",threshold).putBoolean("vibrate",vibration).putBoolean("alerted",false)
            .putString("status",mode.equals("Manual") ? "Manual counting" : "Preparing sensor…").apply();
    }
    void status(String s) { if (!s.equals(status())) p.edit().putString("status",s).apply(); }
    void increment() { if (active()) p.edit().putInt("detected",detected()+1).apply(); }
    void adjust(int n) { if (active() && count()+n>=0) p.edit().putInt("adjust",count()+n-detected()).apply(); }
    void alertedNow() { p.edit().putBoolean("alerted",true).apply(); }
    JSONArray logs() { try { return new JSONArray(p.getString("logs","[]")); } catch(Exception e) { return new JSONArray(); } }
    private void add(String date, int prayer, int target, int count, int detected, long start, long end, boolean complete, String mode) {
        try {
            JSONObject j = new JSONObject();
            j.put("date",date).put("prayer",prayer).put("target",target).put("count",count)
                .put("detected",detected).put("start",start).put("end",end).put("complete",complete).put("mode",mode);
            JSONArray a = logs(); a.put(j);
            SharedPreferences.Editor editor=p.edit().putString("logs",a.toString());
            if(!mode.equals("Manual log"))editor.putBoolean("active",false);
            editor.apply();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    void finish(boolean complete) {
        if (!active()) return;
        add(p.getString("date",LocalDate.now().toString()),prayer(),target(),count(),detected(),started(),System.currentTimeMillis(),complete,mode());
    }
    void discard() { p.edit().putBoolean("active",false).apply(); }
    void manualLog(LocalDate date, int prayer) {
        if (date.isAfter(LocalDate.now()) || completed(date).contains(prayer)) return;
        long now=System.currentTimeMillis();
        add(date.toString(),prayer,TARGETS[prayer],TARGETS[prayer],0,now,now,true,"Manual log");
    }
    List<JSONObject> day(LocalDate date) {
        List<JSONObject> out=new ArrayList<>(); JSONArray a=logs();
        for(int i=a.length()-1;i>=0;i--) { JSONObject j=a.optJSONObject(i); if(j!=null && date.toString().equals(j.optString("date"))) out.add(j); }
        return out;
    }
    Set<Integer> completed(LocalDate date) {
        Set<Integer> out=new HashSet<>();
        for(JSONObject j:day(date)) if(j.optBoolean("complete") && j.optInt("prayer",-1)>=0 && j.optInt("prayer")<5) out.add(j.optInt("prayer"));
        return out;
    }
    void remove(JSONObject entry) {
        JSONArray a=logs(), b=new JSONArray(); boolean removed=false;
        for(int i=a.length()-1;i>=0;i--) {
            JSONObject j=a.optJSONObject(i);
            if(!removed && j!=null && j.toString().equals(entry.toString())) { removed=true; continue; }
            if(j!=null) b.put(j);
        }
        JSONArray ordered=new JSONArray(); for(int i=b.length()-1;i>=0;i--) ordered.put(b.optJSONObject(i));
        p.edit().putString("logs",ordered.toString()).apply();
    }
    int streak() {
        LocalDate d=LocalDate.now(); if(completed(d).size()!=5) d=d.minusDays(1);
        int n=0; while(completed(d).size()==5) { n++; d=d.minusDays(1); } return n;
    }
    String csv() {
        StringBuilder b=new StringBuilder("date,prayer,target,ruku_count,sensor_count,confirmed,mode,start_epoch_ms,end_epoch_ms\n");
        JSONArray a=logs(); for(int i=0;i<a.length();i++) { JSONObject j=a.optJSONObject(i); if(j==null) continue;
            int k=j.optInt("prayer",5); if(k<0||k>=PRAYERS.length) continue;
            b.append(j.optString("date")).append(',').append(PRAYERS[k]).append(',').append(j.optInt("target")).append(',')
             .append(j.optInt("count")).append(',').append(j.optInt("detected")).append(',').append(j.optBoolean("complete")).append(',')
             .append(j.optString("mode")).append(',').append(j.optLong("start")).append(',').append(j.optLong("end")).append('\n');
        } return b.toString();
    }
}
