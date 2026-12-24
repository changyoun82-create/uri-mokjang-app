package com.urimokjang.milktest;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
 private static final String HOME="https://www.seouldairy.co.kr/main.do";
 private static final String MILK="https://www.seouldairy.co.kr/user/Fi/Fi010L.do?CURRENT_MENU_CODE=MENU0018&TOP_MENU_CODE=MENU0001#tab02";
 private WebView web; private TextView status; private Button link, view;
 private android.content.SharedPreferences prefs;
 private Handler h=new Handler(Looper.getMainLooper());
 private String script="",stage="identify"; private boolean active=false, busy=false, finished=false, started=false;
 private int attempts=0, generation=0;
 private boolean trusted(String url) {try {Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&"www.seouldairy.co.kr".equals(u.getHost())&&(u.getPort()==-1||u.getPort()==443)&&u.getUserInfo()==null;}catch(Exception e){return false;}}
 private final Runnable tick=()->probe();
 @Override public void onCreate(Bundle b){
  super.onCreate(b); prefs=getSharedPreferences("milk_test_private",MODE_PRIVATE);
  try(InputStream i=getAssets().open("collector.js"); ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=i.read(buf))!=-1)o.write(buf,0,n);script=o.toString("UTF-8");}catch(Exception e){throw new IllegalStateException(e);}
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.WHITE);
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets p=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(p.left,p.top,p.right,p.bottom);return in;});
  TextView title=new TextView(this);title.setText("우리목장 · 납유 조회 시험");title.setTextSize(19);title.setTextColor(Color.WHITE);title.setBackgroundColor(0xff164b38);title.setPadding(24,18,24,18);root.addView(title);
  status=new TextView(this);status.setPadding(24,12,24,12);status.setTextSize(14);root.addView(status);
  LinearLayout buttons=new LinearLayout(this);link=new Button(this);link.setText("조회 시작 / 다시 조회");link.setOnClickListener(v->start());buttons.addView(link,new LinearLayout.LayoutParams(0,-2,1));view=new Button(this);view.setText("시험 저장 내역");view.setOnClickListener(v->showRows());buttons.addView(view,new LinearLayout.LayoutParams(0,-2,1));root.addView(buttons);
  web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);web.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);web.getSettings().setSaveFormData(false);CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !trusted(r.getUrl().toString());}
   @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap icon){generation++;busy=false;h.removeCallbacks(tick);}
   @Override public void onPageFinished(WebView v,String u){if(trusted(u)&&active&&!finished){h.removeCallbacks(tick);h.postDelayed(tick,1000);}}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,android.net.http.SslError error){handler.cancel();stop("보안 연결 오류: 조회하지 않았습니다.");}
  });
  root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  boolean linked=prefs.contains("account");started=linked;status.setText(linked?"로그인 유지 여부 확인 중…":"공식 서울우유 화면에서 직접 로그인한 뒤 조회 시작을 눌러 주세요. 기존 우리목장에는 저장되지 않습니다.");
  web.loadUrl(HOME);
 }
 private void start(){if(!active)return;finished=false;started=true;stage="identify";attempts=0;generation++;busy=false;h.removeCallbacks(tick);if(!trusted(web.getUrl()))web.loadUrl(HOME);else probe();}
 private void later(){if(active&&!finished){h.removeCallbacks(tick);h.postDelayed(tick,1500);}}
 private void stop(String msg){finished=true;status.setText(msg);h.removeCallbacks(tick);CookieManager.getInstance().flush();}
 private void probe(){
  if(!active||finished||busy||!trusted(web.getUrl()))return;
  if(!started){status.setText("공식 화면에서 로그인 후 조회 시작을 눌러 주세요.");return;}
  if(++attempts>40){stop("응답을 기다렸지만 확인된 자료가 없어요. 다시 조회를 눌러 주세요.");return;}
  busy=true;String command=stage;int g=generation;
  web.evaluateJavascript("(function(){if(!window.__milkCollector){"+script+"}return JSON.stringify(window.__milkCollector.step("+JSONObject.quote(command)+"));})()",raw->{
   if(g!=generation)return;busy=false;if(!active||finished||!trusted(web.getUrl()))return;
   try{
    Object value=new JSONTokener(raw).nextValue();if(!(value instanceof String)){later();return;}
    JSONObject data=new JSONObject((String)value);String st=data.optString("status"),who=data.optString("account");
    if(st.equals("login")){stage="identify";attempts=0;status.setText("서울우유 로그인이 필요해요. 로그인하면 조회를 이어갑니다.");later();return;}
    String bound=prefs.getString("account","");
    if(!bound.isEmpty()&&!bound.equals(who)){stop("등록된 목장과 다른 계정입니다. 저장을 중단했습니다.");return;}
    if(bound.isEmpty()&&!who.isEmpty()){
     finished=true;new AlertDialog.Builder(this).setTitle("시험 조회에 이 계정을 연결할까요?").setMessage(who+"\n날짜와 납유량만 이 휴대폰 시험 저장소에 기록합니다. 기존 우리목장 데이터와 서버 자료는 변경하지 않습니다.").setNegativeButton("취소",(d,w)->stop("연결하지 않았습니다.")).setPositiveButton("연결",(d,w)->{prefs.edit().putString("account",who).apply();start();}).show();return;
    }
    if(st.equals("navigate")){stage="identify";web.loadUrl(MILK);return;}
    if(st.equals("ready")){stage="start";status.setText("이번 반기의 납유량 조회 중…");later();return;}
    if(st.equals("wait")){if(stage.equals("start"))stage="poll";later();return;}
    if(st.equals("restart")){stage="identify";later();return;}
    if(st.equals("error")){stop(data.optString("message","조회 중단"));return;}
    if(st.equals("done")){save(data.getJSONArray("rows"));return;}
    later();
   }catch(Exception e){stop("조회 결과를 안전하게 확인하지 못했습니다. 저장하지 않았습니다.");}
  });
 }
 private void save(JSONArray incoming) throws JSONException {
  JSONObject old=new JSONObject(prefs.getString("rows","{}"));JSONObject next=new JSONObject(old.toString());int add=0,dupe=0,conflict=0;
  for(int i=0;i<incoming.length();i++){JSONObject r=incoming.getJSONObject(i);String d=r.getString("date");double a=r.getDouble("amount");
   if(!d.matches("\\d{4}-\\d{2}-\\d{2}")||!Double.isFinite(a)||a<=0||a>1000000)throw new JSONException("bad row");
   if(old.has(d)){if(old.getDouble(d)==a)dupe++;else conflict++;}else{next.put(d,a);add++;}
  }
  if(!prefs.edit().putString("rows",next.toString()).commit()){stop("시험 저장 실패: 다시 시도해 주세요.");return;}
  stop("시험 저장 완료 · 신규 "+add+"건 · 동일 "+dupe+"건 · 수치 차이 "+conflict+"건 (덮어쓰지 않음)");
 }
 private void showRows(){try{
  JSONObject rows=new JSONObject(prefs.getString("rows","{}"));ArrayList<String> keys=new ArrayList<>();Iterator<String> iter=rows.keys();while(iter.hasNext())keys.add(iter.next());Collections.sort(keys,Collections.reverseOrder());StringBuilder b=new StringBuilder("원본 수치 · 일별 단위 확인 전\n우리목장 정식 기록은 변경하지 않았습니다.\n\n");
  for(String key:keys)b.append(key).append("   ").append(rows.getDouble(key)).append("\n");
  if(keys.isEmpty())b.append("저장된 시험 자료 없음");
  new AlertDialog.Builder(this).setTitle("시험 저장 내역 ("+keys.size()+"일)").setMessage(b.toString()).setPositiveButton("닫기",null).show();
 }catch(Exception e){status.setText("시험 저장 데이터를 불러오지 못했습니다.");}}
 @Override protected void onResume(){super.onResume();active=true;if(web!=null){web.onResume();if(prefs.contains("account")&&finished){started=true;finished=false;attempts=0;stage="identify";}h.postDelayed(tick,1200);}}
 @Override protected void onPause(){active=false;generation++;busy=false;h.removeCallbacks(tick);CookieManager.getInstance().flush();if(web!=null)web.onPause();super.onPause();}
 @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);if(web!=null)web.destroy();super.onDestroy();}
}
