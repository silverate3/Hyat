package iq.hyat.calls;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.telephony.*;
import java.util.concurrent.atomic.AtomicBoolean;
final class Forwarder {
    static final String CHANNEL="hyat_events";
    static String code(Context c,boolean on){return on?"*21*"+Planner.p(c).getString("number","")+"#":"##21#";}
    static boolean valid(String n){return n.matches("\\+?[0-9]{7,15}");}
    static void channel(Context c){c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"حالة تحويل المكالمات",NotificationManager.IMPORTANCE_HIGH));}
    static void report(Context c,boolean on,String s,boolean manual){
        String title=on?"تفعيل تحويل المكالمات":"إلغاء تحويل المكالمات";
        Planner.p(c).edit().putString("last",title+"\n"+s).putLong("lastTime",System.currentTimeMillis()).apply();
        channel(c);Intent i=new Intent(c,MainActivity.class).putExtra("manual",manual).putExtra("on",on);
        PendingIntent pi=PendingIntent.getActivity(c,21,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        c.getSystemService(NotificationManager.class).notify(30,new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(s).setStyle(new Notification.BigTextStyle().bigText(s)).setAutoCancel(true).setContentIntent(pi).build());
    }
    static void run(Context original,boolean on,Runnable done){
        Context c=original.getApplicationContext();Handler h=new Handler(Looper.getMainLooper());AtomicBoolean ended=new AtomicBoolean(false);
        java.util.function.BiConsumer<String,Boolean> finish=(s,m)->{if(ended.compareAndSet(false,true)){try{report(c,on,s,m);}finally{done.run();}}};
        if(on&&!valid(Planner.p(c).getString("number",""))){finish.accept("رقم التحويل غير صالح",false);return;}
        if(c.checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED||c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED){finish.accept("صلاحيات الهاتف غير متاحة. افتح التطبيق للتنفيذ اليدوي.",true);return;}
        int id=Planner.p(c).getInt("sim",-1);
        try{
            SubscriptionInfo info=c.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfo(id);
            if(info==null){finish.accept("الشريحة المختارة غير متاحة. تحقق من الإعدادات.",true);return;}
            TelephonyManager tm=c.getSystemService(TelephonyManager.class).createForSubscriptionId(id);
            h.postDelayed(()->finish.accept("لم يصل رد مؤكد من الشبكة. تحقق يدوياً.",true),8000);
            tm.sendUssdRequest(code(c,on),new TelephonyManager.UssdResponseCallback(){
                @Override public void onReceiveUssdResponse(TelephonyManager t,String request,CharSequence response){finish.accept("رد الشبكة (تحقق من مضمونه): "+response,false);}
                @Override public void onReceiveUssdResponseFailed(TelephonyManager t,String request,int error){finish.accept("تعذر التنفيذ التلقائي ("+error+"). اضغط للتنفيذ اليدوي.",true);}
            },h);
        }catch(RuntimeException e){finish.accept("منع النظام الطلب أو تعذرت الشبكة. اضغط للتنفيذ اليدوي.",true);}
    }
}
