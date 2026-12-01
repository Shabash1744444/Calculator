package ru.autocontinue;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
public final class MainActivity extends Activity {
 static final String PREFS="settings", DEFAULT_TEXT="Продолжай разработку";
 private EditText phrase,minutes; private TextView status; private SharedPreferences prefs;
 @Override public void onCreate(Bundle b){
 super.onCreate(b); prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
 LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
 int p=(int)(24*getResources().getDisplayMetrics().density); l.setPadding(p,p*2,p,p);
 ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.addView(l); setContentView(scroll);
 TextView title=new TextView(this);title.setText("AutoContinue");title.setTextSize(30);l.addView(title);
 label(l,"Фраза для отправки"); phrase=new EditText(this);phrase.setText(prefs.getString("phrase",DEFAULT_TEXT));l.addView(phrase);
 label(l,"Интервал, минут (1–1440)");minutes=new EditText(this);minutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);minutes.setText(String.valueOf(prefs.getInt("minutes",11)));l.addView(minutes);
 button(l,"Сохранить настройки",v->{if(save())Toast.makeText(this,"Настройки сохранены. Применятся при следующем пуске.",Toast.LENGTH_LONG).show();});
 button(l,"Разрешить специальные возможности",v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
 button(l,"Открыть ChatGPT",v->{if(!save())return;Intent i=getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt");if(i!=null)startActivity(i);else Toast.makeText(this,"ChatGPT не установлен",Toast.LENGTH_LONG).show();});
 button(l,"Остановить цикл",v->{if(ContinueService.instance!=null)ContinueService.instance.stop("Остановлено вручную");update();});
 status=new TextView(this);l.addView(status);
 label(l,"Открой нужный чат и нажми «Пуск» на плавающей панели. Первая отправка сразу, следующие — по таймеру. Не переключай чат во время работы. Если кнопка отправки не распознана, нажатие пропускается.");
 label(l,"Для долгой работы оставь устройство разблокированным. Панель удерживает экран включённым при активном цикле.");
 }
 private void label(LinearLayout l,String s){TextView t=new TextView(this);t.setText(s);t.setTextSize(16);t.setPadding(0,12,0,8);l.addView(t);}
 private void button(LinearLayout l,String s,View.OnClickListener click){Button b=new Button(this);b.setText(s);b.setOnClickListener(click);l.addView(b);}
 private boolean save(){String s=phrase.getText().toString().trim();int n;try{n=Integer.parseInt(minutes.getText().toString());}catch(NumberFormatException e){n=0;}if(s.isEmpty()||n<1||n>1440){Toast.makeText(this,"Введите фразу и интервал от 1 до 1440 минут",Toast.LENGTH_LONG).show();return false;}prefs.edit().putString("phrase",s).putInt("minutes",n).apply();return true;}
 private void update(){if(status!=null)status.setText(ContinueService.instance==null?"Служба не подключена":"Служба подключена. Отправок: "+ContinueService.instance.sent);}
 @Override protected void onResume(){super.onResume();update();}
}