package com.namaztracker;
import android.app.*;
import android.content.*;
import android.hardware.*;
import android.os.*;

public final class TrackingService extends Service implements SensorEventListener {
    static volatile boolean running;
    static final String STOP = "com.namaztracker.PAUSE";
    private Store store;
    private SensorManager sensors;
    private PowerManager.WakeLock lock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final float[] gravity = new float[3], baseline = new float[3], candidate = new float[3];
    private boolean initialized, calibrated, usingAccelerometer;
    private long begin, stableSince = -1;
    private RukuDetector detector;
    @Override public void onCreate() { super.onCreate(); store = new Store(this); }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if(intent!=null && STOP.equals(intent.getAction())) { store.status("Motion paused — resume or count manually"); stopSelf(); return START_NOT_STICKY; }
        if(running) return START_NOT_STICKY;
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel("tracking","Prayer tracking",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null); channel.enableVibration(false); nm.createNotificationChannel(channel);
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent pause=PendingIntent.getService(this,2,new Intent(this,TrackingService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(this,"tracking").setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Namaz motion tracking").setContentText("Tracking is active. Open to review or finish.")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Pause motion",pause).build()).build();
        startForeground(12,n);
        if(!store.active() || "Manual".equals(store.mode())) { stopSelf(); return START_NOT_STICKY; }
        sensors=getSystemService(SensorManager.class);
        Sensor s=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if(s==null) { s=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); usingAccelerometer=true; }
        if(s==null || !sensors.registerListener(this,s,SensorManager.SENSOR_DELAY_GAME)) {
            store.status("No usable motion sensor — count manually"); stopSelf(); return START_NOT_STICKY;
        }
        running=true; begin=SystemClock.elapsedRealtime();
        detector=new RukuDetector("Sequence".equals(store.mode()),store.threshold());
        lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"NamazTracker:Motion");
        lock.setReferenceCounted(false); lock.acquire(45*60*1000L);
        handler.postDelayed(()->{store.status("45-minute limit reached — review or resume"); stopSelf();},45*60*1000L);
        store.status("Place phone securely; stand still after 5 seconds");
        return START_NOT_STICKY;
    }
    @Override public void onSensorChanged(SensorEvent event) {
        if(!running || !store.active()) return;
        for(int i=0;i<3;i++) gravity[i]=!initialized||!usingAccelerometer?event.values[i]:0.88f*gravity[i]+0.12f*event.values[i];
        initialized=true;
        long now=SystemClock.elapsedRealtime();
        if(!calibrated) {
            if(now-begin<5000) return;
            if(stableSince<0 || RukuDetector.angle(candidate,gravity)>7 || !Double.isFinite(RukuDetector.angle(candidate,gravity))) {
                System.arraycopy(gravity,0,candidate,0,3); stableSince=now;
            }
            store.status("Calibrating — stay upright and still");
            if(now-stableSince<2000) return;
            System.arraycopy(gravity,0,baseline,0,3); calibrated=true;
        }
        if(detector.update(event.timestamp/1_000_000L,RukuDetector.angle(baseline,gravity))) {
            store.increment();
            if(store.vibration() && !store.alerted() && store.count()==store.target()) {
                store.alertedNow(); Vibrator v=getSystemService(Vibrator.class);
                if(v!=null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(100,VibrationEffect.DEFAULT_AMPLITUDE));
            }
        }
        store.status(detector.status());
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) { }
    @Override public void onDestroy() {
        running=false; handler.removeCallbacksAndMessages(null);
        if(sensors!=null) sensors.unregisterListener(this);
        if(lock!=null && lock.isHeld()) lock.release();
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
