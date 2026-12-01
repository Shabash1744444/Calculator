package ru.autocontinue;
import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;
public final class ContinueService extends AccessibilityService {
 static ContinueService instance;
 private static final String TARGET="com.openai.chatgpt";
 private final Handler h=new Handler(Looper.getMainLooper());
 private WindowManager wm; private LinearLayout panel;private WindowManager.LayoutParams layout;private Button toggle;private TextView status;
 private boolean running=false,pending=false;private long interval=660000,next=0,generation=0;private String phrase=MainActivity.DEFAULT_TEXT,note="Открой нужный чат";int sent=0,attempts=0;
 private final Runnable tick=this::tick;
 private final Runnable clock=new Runnable(){public void run(){refresh();if(running)h.postDelayed(this,1000);}};
 @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;wm=getSystemService(WindowManager.class);showPanel();}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void showPanel(){
 if(panel!=null)return;
 panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(6),dp(2),dp(6),dp(2));panel.setBackgroundColor(0xE6252525);
 toggle=new Button(this);toggle.setText("Пуск");toggle.setTextSize(12);toggle.setMinHeight(dp(36));toggle.setMinimumHeight(0);
 toggle.setOnClickListener(v->{if(running)stop("Остановлено вручную");else start();});panel.addView(toggle);
 status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(11);status.setMaxWidth(dp(160));panel.addView(status);
 layout=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
 layout.gravity=Gravity.TOP|Gravity.END;layout.y=dp(112);wm.addView(panel,layout);refresh();}
 private void start(){
 AccessibilityNodeInfo r=targetRoot();if(r==null){note="Сначала открой ChatGPT";refresh();return;}
 SharedPreferences p=getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE);phrase=p.getString("phrase",MainActivity.DEFAULT_TEXT);interval=60000L*Math.max(1,Math.min(1440,p.getInt("minutes",11)));
 running=true;pending=false;generation++;next=SystemClock.elapsedRealtime();note="Запуск";
 layout.flags|=WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;wm.updateViewLayout(panel,layout);
 h.removeCallbacks(tick);h.post(tick);h.removeCallbacks(clock);h.post(clock);}
 void stop(String why){running=false;pending=false;generation++;h.removeCallbacksAndMessages(null);note=why;if(panel!=null){layout.flags&=~WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;wm.updateViewLayout(panel,layout);}refresh();}
 private void refresh(){if(status==null)return;toggle.setText(running?"Стоп":"Пуск");long sec=Math.max(0,(next-SystemClock.elapsedRealtime()+999)/1000);status.setText("Отправок: "+sent+" / попыток: "+attempts+"\n"+(running?String.format(Locale.ROOT,"След.: %02d:%02d\n",sec/60,sec%60):"")+note);}
 private AccessibilityNodeInfo targetRoot(){AccessibilityNodeInfo r=getRootInActiveWindow();if(r==null||!TARGET.contentEquals(r.getPackageName()==null?"":r.getPackageName()))return null;return r;}
 private void tick(){
 if(!running)return;long now=SystemClock.elapsedRealtime();if(now<next){h.postDelayed(tick,next-now);return;}next=now+interval;h.postDelayed(tick,interval);attempts++;
 if(pending){note="Предыдущая попытка не завершена";refresh();return;}
 PowerManager pm=getSystemService(PowerManager.class);if(pm==null||!pm.isInteractive()){note="Экран выключен: пропуск";refresh();return;}
 AccessibilityNodeInfo root=targetRoot();if(root==null){note="ChatGPT не открыт: пропуск";refresh();return;}
 AccessibilityNodeInfo edit=findEditor(root);if(edit==null){note="Поле ввода не найдено";refresh();return;}
 String old=contents(edit);if(!old.isEmpty()&&!old.equals(phrase)){note="Чужой черновик: пропуск";refresh();return;}
 pending=true;long token=generation;
 if(!old.equals(phrase)){Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,phrase);if(!edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)){finish("Вставка недоступна");return;}}
 note="Проверяю стрелку отправки";refresh();h.postDelayed(()->trySend(token,0),350);}
 private void trySend(long token,int retry){
 if(!running||token!=generation)return;AccessibilityNodeInfo root=targetRoot();if(root==null){finish("Чат потерял фокус");return;}
 AccessibilityNodeInfo edit=findEditor(root);if(edit!=null&&contents(edit).equals(phrase)){AccessibilityNodeInfo send=findSend(root,edit);if(send!=null){if(!send.performAction(AccessibilityNodeInfo.ACTION_CLICK)){finish("Кнопка не нажалась");return;}note="Нажата отправка";refresh();h.postDelayed(()->confirm(token,0),500);return;}}
 if(retry<7){h.postDelayed(()->trySend(token,retry+1),350);return;}finish("Стрелка не распознана: пропуск");}
 private void confirm(long token,int retry){if(!running||token!=generation)return;AccessibilityNodeInfo root=targetRoot();AccessibilityNodeInfo e=root==null?null:findEditor(root);if(e!=null&&contents(e).isEmpty()){sent++;finish("Поле очистилось");return;}if(retry<5){h.postDelayed(()->confirm(token,retry+1),500);return;}finish("Отправка не подтверждена");}
 private void finish(String s){pending=false;note=s;refresh();}
 private static String contents(AccessibilityNodeInfo n){if(android.os.Build.VERSION.SDK_INT>=26&&n.isShowingHintText())return "";CharSequence t=n.getText();return t==null?"":t.toString();}
 private static String norm(CharSequence x){return x==null?"":x.toString().trim().toLowerCase(Locale.ROOT);}
 private static ArrayList<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){ArrayList<AccessibilityNodeInfo> q=new ArrayList<>();q.add(root);for(int i=0;i<q.size()&&q.size()<6000;i++){AccessibilityNodeInfo n=q.get(i);for(int j=0;j<n.getChildCount()&&q.size()<6000;j++){AccessibilityNodeInfo c=n.getChild(j);if(c!=null)q.add(c);}}return q;}
 private static AccessibilityNodeInfo findEditor(AccessibilityNodeInfo root){AccessibilityNodeInfo result=null;for(AccessibilityNodeInfo n:nodes(root)){if(!n.isVisibleToUser()||!n.isEnabled()||!n.isEditable())continue;if(result!=null)return null;result=n;}return result;}
 private static boolean sendLabel(String s){return s.equals("send")||s.equals("send message")||s.equals("send prompt")||s.equals("отправить")||s.equals("отправить сообщение")||s.equals("отправить запрос");}
 private static boolean stopLabel(String s){return s.contains("stop")||s.contains("cancel")||s.contains("останов")||s.contains("отмен")||s.contains("прерва");}
 private AccessibilityNodeInfo findSend(AccessibilityNodeInfo root,AccessibilityNodeInfo edit){
 Rect er=new Rect();edit.getBoundsInScreen(er);AccessibilityNodeInfo result=null;
 for(AccessibilityNodeInfo n:nodes(root)){if(!n.isVisibleToUser()||!n.isEnabled())continue;String desc=norm(n.getContentDescription()),text=norm(n.getText()),id=norm(n.getViewIdResourceName());if(stopLabel(desc)||stopLabel(text)||stopLabel(id))continue;if(!sendLabel(desc)&&!sendLabel(text))continue;
 AccessibilityNodeInfo c=n;for(int i=0;i<3&&c!=null&&!c.isClickable();i++)c=c.getParent();
 if(c==null||!c.isClickable()||!c.isEnabled()||!c.isVisibleToUser()||stopLabel(norm(c.getContentDescription()))||stopLabel(norm(c.getText()))||stopLabel(norm(c.getViewIdResourceName())))continue;
 Rect b=new Rect();c.getBoundsInScreen(b);if(b.isEmpty()||b.width()>dp(120)||b.height()>dp(120)||b.centerX()<er.centerX()||b.centerY()<er.top-dp(40)||b.centerY()>er.bottom+dp(120))continue;
 if(result!=null&&!result.equals(c))return null;result=c;}return result;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){stop("Служба прервана");}
 @Override public void onDestroy(){h.removeCallbacksAndMessages(null);running=false;instance=null;if(panel!=null){wm.removeView(panel);panel=null;}super.onDestroy();}
}