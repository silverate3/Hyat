package iq.hyat.calls;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.telephony.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.ZonedDateTime;
import java.text.DateFormat;
import java.util.*;
public class MainActivity extends Activity {
    final int NAVY=0xff10253F, TEAL=0xff087F8C, MUTED=0xff52657A, BG=0xffF1F5F9;
    LinearLayout root; EditText number; Spinner sim; Switch enabled; Button startBtn,endBtn; TextView status, timing; CheckBox[] days=new CheckBox[7];
    List<SubscriptionInfo> sims=new ArrayList<>(); int start,end;
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable shape(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));return t;}
    LinearLayout card(){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(12),dp(16),dp(12));box.setBackground(shape(Color.WHITE,18));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);root.addView(box,lp);return box;}
    Button button(LinearLayout parent,String label,boolean primary,Runnable r){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(primary?Color.WHITE:NAVY);b.setBackground(shape(primary?TEAL:0xffE2E8F0,12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.topMargin=dp(8);parent.addView(b,lp);b.setOnClickListener(v->r.run());return b;}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);Forwarder.channel(this);build();permissions();}
    @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleNotification();}
    @Override public void onResume(){super.onResume();if(root!=null){loadSims();refresh();handleNotification();}}
    void permissions(){List<String> p=new ArrayList<>();for(String s:new String[]{Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE})if(checkSelfPermission(s)!=PackageManager.PERMISSION_GRANTED)p.add(s);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.POST_NOTIFICATIONS);if(!p.isEmpty())requestPermissions(p.toArray(new String[0]),1);}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] g){super.onRequestPermissionsResult(request,p,g);loadSims();refresh();}
    void build(){
        android.content.SharedPreferences p=Planner.p(this);start=p.getInt("start",1320);end=p.getInt("end",480);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setPadding(dp(20),dp(24),dp(20),dp(24));root.setBackgroundColor(BG);scroll.addView(root);setContentView(scroll);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(20)+bars.left,dp(24)+bars.top,dp(20)+bars.right,dp(24)+bars.bottom);return insets;});
        root.addView(text("HYAT  /  LIFE CALLS",13,TEAL,true));root.addView(text("مكالمات الحياة",30,NAVY,true));root.addView(text("إدارة تحويل المكالمات • آسياسيل",15,MUTED,false));
        LinearLayout a=card();a.addView(text("الجدولة",20,NAVY,true));enabled=new Switch(this);enabled.setText("تشغيل الجدولة التلقائية");enabled.setChecked(p.getBoolean("enabled",false));a.addView(enabled);timing=text("",14,MUTED,false);a.addView(timing);
        LinearLayout b=card();b.addView(text("رقم التحويل والشريحة",19,NAVY,true));number=new EditText(this);number.setHint("07XXXXXXXXX");number.setInputType(InputType.TYPE_CLASS_PHONE);number.setTextDirection(View.TEXT_DIRECTION_LTR);number.setSingleLine(true);number.setText(p.getString("number",""));b.addView(number);sim=new Spinner(this);b.addView(sim,new LinearLayout.LayoutParams(-1,dp(48)));button(b,"تحديث الشرائح والصلاحيات",false,()->{permissions();loadSims();});
        LinearLayout c=card();c.addView(text("أوقات العمل",19,NAVY,true));startBtn=button(c,"",false,()->pick(true));endBtn=button(c,"",false,()->pick(false));labels();c.addView(text("أيام بدء التحويل",15,NAVY,true));String[] names={"الاثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت","الأحد"};int mask=p.getInt("days",127);
        for(int j=0;j<7;j++){days[j]=new CheckBox(this);days[j].setText(names[j]);days[j].setChecked((mask&(1<<j))!=0);c.addView(days[j]);}c.addView(text("إذا كان الإلغاء صباح اليوم التالي، يُحسب ضمن فترة يوم البدء.",13,MUTED,false));button(c,"حفظ الجدولة وتطبيق الحالة الحالية",true,()->save(true));
        LinearLayout d=card();d.addView(text("التحكم المباشر",19,NAVY,true));button(d,"تفعيل الآن (محاولة تلقائية)",true,()->manualAttempt(true));button(d,"إلغاء الآن (محاولة تلقائية)",false,()->manualAttempt(false));button(d,"فتح رمز التفعيل في الهاتف",false,()->dial(true));button(d,"فتح رمز الإلغاء في الهاتف",false,()->dial(false));button(d,"فحص التحويل من الهاتف",false,()->openDial("*#21#"));button(d,"إلغاء كل أنواع التحويل (آسياسيل)",false,()->new AlertDialog.Builder(this).setTitle("إلغاء جميع التحويلات").setMessage("هذا الرمز قد يلغي تحويلات أخرى مثل البريد الصوتي أيضاً. هل تريد فتحه؟").setPositiveButton("فتح",(x,y)->openDial("##002#")).setNegativeButton("رجوع",null).show());
        LinearLayout e=card();e.addView(text("آخر نتيجة",19,NAVY,true));status=text("",14,MUTED,false);e.addView(status);button(e,"صلاحية المواعيد الدقيقة",false,()->{if(Build.VERSION.SDK_INT>=31&&!Planner.exact(this))startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));else toast("المواعيد الدقيقة متاحة");});button(e,"إعدادات التطبيق والبطارية",false,()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        root.addView(text("التشغيل التلقائي تجريبي: قد يمنع أندرويد أو المشغّل طلب التحويل. عند الفشل افتح الإشعار وأكمل من تطبيق الهاتف. قد تُحسب أجور للمكالمات المحوّلة. لا تُعد نتيجة الطلب إثباتاً لحالة الشبكة.",13,MUTED,false));loadSims();refresh();
    }
    void loadSims(){if(sim==null)return;int selected=Planner.p(this).getInt("sim",-1);if(sim.getSelectedItemPosition()>=0&&sim.getSelectedItemPosition()<sims.size())selected=sims.get(sim.getSelectedItemPosition()).getSubscriptionId();sims.clear();try{if(checkSelfPermission(Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED){List<SubscriptionInfo> all=getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList();if(all!=null)sims.addAll(all);}}catch(RuntimeException ignored){}List<String> names=new ArrayList<>();int index=0;for(int j=0;j<sims.size();j++){SubscriptionInfo info=sims.get(j);names.add("SIM "+(info.getSimSlotIndex()+1)+" — "+info.getCarrierName());if(info.getSubscriptionId()==selected)index=j;}if(names.isEmpty())names.add("لا توجد شريحة متاحة");ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sim.setAdapter(adapter);sim.setSelection(index);}
    void pick(boolean first){int v=first?start:end;new TimePickerDialog(this,(view,h,m)->{if(first)start=h*60+m;else end=h*60+m;labels();},v/60,v%60,true).show();}
    String fmt(int m){return String.format(Locale.US,"%02d:%02d",m/60,m%60);}
    void labels(){startBtn.setText("تفعيل التحويل  •  "+fmt(start));endBtn.setText("إلغاء التحويل  •  "+fmt(end));}
    String normalized(){StringBuilder b=new StringBuilder();for(char ch:number.getText().toString().toCharArray()){int digit=Character.digit(ch,10);if(digit>=0)b.append(digit);else if(ch=='+'||(!Character.isWhitespace(ch)&&ch!='-'))b.append(ch);}return b.toString();}
    boolean store(){String n=normalized();int mask=0;for(int j=0;j<7;j++)if(days[j].isChecked())mask|=1<<j;if(!Forwarder.valid(n)){toast("أدخل رقم هاتف صالحاً");return false;}if(start==end||mask==0){toast("حدد وقتين مختلفين ويوماً واحداً على الأقل");return false;}int idx=sim.getSelectedItemPosition();if(idx<0||idx>=sims.size()){toast("اختر شريحة صالحة وامنح الصلاحيات");return false;}Planner.p(this).edit().putString("number",n).putInt("start",start).putInt("end",end).putInt("days",mask).putInt("sim",sims.get(idx).getSubscriptionId()).putBoolean("enabled",enabled.isChecked()).apply();Planner.schedule(this);refresh();return true;}
    void save(boolean apply){if(!store())return;toast("تم حفظ الإعدادات");if(apply&&enabled.isChecked()){attempt(Planner.active(this,ZonedDateTime.now()));if(!Planner.exact(this)&&Build.VERSION.SDK_INT>=31)new AlertDialog.Builder(this).setTitle("دقة المواعيد").setMessage("اسمح بالمواعيد الدقيقة حتى لا يتأخر التنفيذ.").setPositiveButton("الإعدادات",(d,w)->startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())))).setNegativeButton("لاحقاً",null).show();}else toast("إيقاف الجدولة لا يلغي التحويل الحالي؛ استخدم زر الإلغاء.");}
    void manualAttempt(boolean on){if(on&&!Forwarder.valid(normalized())){toast("أدخل رقم هاتف صالحاً");return;}if(sim.getSelectedItemPosition()<0||sim.getSelectedItemPosition()>=sims.size()){toast("اختر الشريحة");return;}if(!store())return;attempt(on);}
    void attempt(boolean on){new AlertDialog.Builder(this).setTitle(on?"تفعيل التحويل":"إلغاء التحويل").setMessage(on?"سيُرسل طلب تحويل جميع المكالمات للرقم المحدد على الشريحة المختارة. قد تترتب أجور اتصال.":"سيُرسل طلب إلغاء التحويل غير المشروط على الشريحة المختارة.").setPositiveButton("تنفيذ",(d,w)->{status.setText("جارٍ طلب الشبكة…");Forwarder.run(this,on,()->runOnUiThread(this::refresh));}).setNegativeButton("رجوع",null).show();}
    void dial(boolean on){String n=normalized();if(on&&!Forwarder.valid(n)){toast("أدخل رقم هاتف صالحاً");return;}openDial(on?"*21*"+n+"#":"##21#");}
    void openDial(String code){try{startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",code,null)));toast("اختر شريحة آسياسيل واضغط اتصال");}catch(RuntimeException e){toast("تعذر فتح الهاتف. الرمز: "+code);}}
    void handleNotification(){Intent i=getIntent();if(i!=null&&i.getBooleanExtra("manual",false)){boolean on=i.getBooleanExtra("on",false);i.removeExtra("manual");new AlertDialog.Builder(this).setTitle("تنفيذ يدوي").setMessage("تعذر تنفيذ الطلب تلقائياً أو تأكيده. هل تريد فتح الرمز في تطبيق الهاتف؟").setPositiveButton("فتح الهاتف",(d,w)->dial(on)).setNegativeButton("رجوع",null).show();}}
    void refresh(){if(status==null)return;android.content.SharedPreferences p=Planner.p(this);long t=p.getLong("lastTime",0);status.setText(p.getString("last","لم يتم إرسال أي طلب بعد")+(t>0?"\n"+DateFormat.getDateTimeInstance().format(new Date(t)):""));long n=Planner.enabled(this)?Planner.next(this):0;timing.setText((Planner.enabled(this)?"الجدولة محفوظة ومفعلة":"الجدولة متوقفة")+"\n"+(n>0?"الموعد القادم: "+DateFormat.getDateTimeInstance().format(new Date(n)):"لا توجد مواعيد نشطة")+"\n"+(Planner.exact(this)?"المواعيد الدقيقة متاحة":"قد تتأخر المواعيد: امنح صلاحية التنبيه الدقيق"));}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
