package com.deepscan.pi;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.media.*;
import org.json.JSONObject;
public class MainActivity extends Activity {
 WebView web; volatile boolean running; volatile int generation; AudioRecord recorder;
 @Override public void onCreate(Bundle b){super.onCreate(b);web=new WebView(this);setContentView(web);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.addJavascriptInterface(new Bridge(),"NativeMic");web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !r.getUrl().toString().equals("https://appassets.androidplatform.net/index.html");}
 @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){if(r.getUrl().toString().equals("https://appassets.androidplatform.net/index.html")){try{return new WebResourceResponse("text/html","UTF-8",getAssets().open("index.html"));}catch(Exception e){return null;}}return new WebResourceResponse("text/plain","UTF-8",new java.io.ByteArrayInputStream(new byte[0]));}
 });web.loadUrl("https://appassets.androidplatform.net/index.html");}
 class Bridge {
 @JavascriptInterface public void start(){runOnUiThread(()->{if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);else begin();});}
 @JavascriptInterface public void stop(){runOnUiThread(()->end());}
 }
 void js(String s){runOnUiThread(()->web.evaluateJavascript(s,null));}
 void begin(){if(running)return; final int token=++generation;running=true;new Thread(()->{
 AudioRecord a=null;
 try{
 for(int hz:new int[]{48000,44100,16000}){for(int src:new int[]{MediaRecorder.AudioSource.MIC,MediaRecorder.AudioSource.DEFAULT}){try{int n=AudioRecord.getMinBufferSize(hz,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(n<=0)continue;a=new AudioRecord(src,hz,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(n*2,4096));if(a.getState()==AudioRecord.STATE_INITIALIZED){a.startRecording();if(a.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)break;}a.release();a=null;}catch(Exception e){if(a!=null)a.release();a=null;}}if(a!=null)break;}
 if(a==null)throw new IllegalStateException("AudioRecord initialization failed");
 if(token!=generation)return;
 final int hz=a.getSampleRate();js("nativeStarted("+hz+")");short[] buf=new short[1024];
 while(running&&token==generation){int n=a.read(buf,0,buf.length);if(n<0)throw new IllegalStateException("AudioRecord read: "+n);if(n==0)continue;StringBuilder s=new StringBuilder("nativeSamples([");for(int i=0;i<n;i++){if(i>0)s.append(',');s.append(buf[i]);}s.append("])");final String payload=s.toString();runOnUiThread(()->{if(token==generation&&running)web.evaluateJavascript(payload,null);});}
 }catch(Exception e){if(token==generation){running=false;js("nativeError("+JSONObject.quote(e.toString())+")");}}finally{if(a!=null){try{a.stop();}catch(Exception ignored){}a.release();}if(token==generation)running=false;}
 }).start();}
 void end(){running=false;generation++;}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)begin();else js("nativeError('Microphone permission denied')");}}
 @Override protected void onStop(){super.onStop();end();web.evaluateJavascript("stopMic()",null);}
}