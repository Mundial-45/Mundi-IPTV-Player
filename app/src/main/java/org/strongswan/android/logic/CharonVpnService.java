/*
 * JNI host for strongSwan libandroidbridge. The native library looks up this
 * class, BuilderAdapter, SimpleFetcher, NetworkManager and Scheduler by name.
 * GPLv2 or later (strongSwan), used here under Mundi's GPLv3.
 *
 * Service field initializers run before attachBaseContext(). Context calls
 * such as getPackageName() or PendingIntent.getActivity() must wait until
 * onCreate(), matching upstream CharonVpnService which only builds the
 * VpnService.Builder after the service is attached.
 */
package org.strongswan.android.logic;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import com.mundi.iptvplayer.AppLocale;
import com.mundi.iptvplayer.ErrorLog;
import com.mundi.iptvplayer.Ikev2Diag;
import com.mundi.iptvplayer.Ikev2Guard;
import com.mundi.iptvplayer.Ikev2Trust;
import com.mundi.iptvplayer.Ikev2Vpn;
import com.mundi.iptvplayer.Main;

import java.io.File;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;

public class CharonVpnService extends VpnService implements Runnable
{
 public static final String ACTION_STOP="com.mundi.iptvplayer.IKEV2_STOP";
 public static final String EXTRA_SERVER="server";
 public static final String EXTRA_REMOTE="remote";
 public static final String EXTRA_USER="user";
 public static final String EXTRA_PASS="pass";
 public static final int STATE_CHILD_SA_UP=1;
 public static final int STATE_CHILD_SA_DOWN=2;
 public static final int STATE_AUTH_ERROR=3;
 public static final int STATE_PEER_AUTH_ERROR=4;
 public static final int STATE_LOOKUP_ERROR=5;
 public static final int STATE_UNREACHABLE_ERROR=6;
 public static final int STATE_CERTIFICATE_UNAVAILABLE=7;
 public static final int STATE_GENERIC_ERROR=8;
 public static final int STATE_INIT_ERROR=9;

 private static volatile CharonVpnService running;
 private static volatile boolean nativesLoaded;
 private BuilderAdapter builder;
 private Thread worker;
 private volatile boolean stop;
 private volatile boolean charonUp;
 private String server="";
 private String remote="";
 private String user="";
 private String pass="";
 private String esp;

 static {
  try{
   // Official StrongSwanApplication loads only androidbridge. JNI_OnLoad then
   // dlopens libstrongswan/libcharon/libipsec with RTLD_GLOBAL so plugin
   // symbols are visible to dlsym(RTLD_DEFAULT).
   System.loadLibrary("androidbridge");
   nativesLoaded=true;
  }catch(Throwable ignored){
   nativesLoaded=false;
  }
 }

 @Override protected void attachBaseContext(android.content.Context base){
  super.attachBaseContext(base);
  try{AppLocale.INSTANCE.bind(this);}catch(Throwable ignored){}
  try{Ikev2Diag.INSTANCE.installVpnCrashHandler(this);}catch(Throwable ignored){}
 }

 public static String getAndroidVersion(){return Build.VERSION.RELEASE;}
 public static String getDeviceString(){return Build.MODEL;}

 public static boolean isRunning(){return running!=null;}

 @Override public void onCreate(){
  super.onCreate();
  builder=new BuilderAdapter();
  Ikev2Diag.INSTANCE.installVpnCrashHandler(this);
 }

 @Override public int onStartCommand(Intent intent,int flags,int startId){
  try{
   ErrorLog.INSTANCE.init(this);
   Ikev2Diag.INSTANCE.installVpnCrashHandler(this);
   if(builder==null)builder=new BuilderAdapter();
   if(intent==null){stopSelf();return START_NOT_STICKY;}
   if(ACTION_STOP.equals(intent.getAction())){
    // Ending charon closes the tunnel; only then does the system let the service go.
    endWorker();
    stopForeground(true);
    stopSelf(startId);
    return START_NOT_STICKY;
   }
   server=intent.getStringExtra(EXTRA_SERVER);
   remote=intent.getStringExtra(EXTRA_REMOTE);
   user=intent.getStringExtra(EXTRA_USER);
   pass=intent.getStringExtra(EXTRA_PASS);
   esp=intent.getStringExtra("esp");
   if(remote!=null)remote=Ikev2Trust.remoteId(remote);
   if(user!=null)user=Ikev2Trust.eapIdentity(user);
   if(server==null || remote==null || user==null || pass==null){stopSelf();return START_NOT_STICKY;}
   startAsForeground();
   if(!nativesLoaded){
    failInit("no se pudieron cargar las bibliotecas IKEv2");
    stopSelf();
    return START_NOT_STICKY;
   }
   if(worker==null){
    stop=false;
    running=this;
    worker=new Thread(this,"ikev2-charon");
    worker.start();
   }
   return START_STICKY;
  }catch(Throwable t){
   fail(t);
   stopSelf();
   return START_NOT_STICKY;
  }
 }

 private void endWorker(){
  stop=true;
  Thread t=worker;
  if(t!=null)t.interrupt();
  try{if(t!=null)t.join(8000);}catch(InterruptedException ignored){}
  worker=null;
 }

 @Override public void onDestroy(){
  endWorker();
  if(running==this)running=null;
  if(Ikev2Diag.INSTANCE.lastStatus(this)!=STATE_INIT_ERROR){
   Ikev2Diag.INSTANCE.writeStatus(this,STATE_CHILD_SA_DOWN);
  }
  broadcast(Ikev2Vpn.ACTION_DOWN,0);
  super.onDestroy();
 }

 @Override public void onRevoke(){
  Ikev2Diag.INSTANCE.writeStatus(this,STATE_CHILD_SA_DOWN);
  broadcast(Ikev2Vpn.ACTION_REVOKED,0);
  stopSelf();
 }

 @Override public void run(){
  SimpleFetcher.enable();
  File logDir=getNoBackupFilesDir();
  File logFile=new File(logDir,"charon.log");
  if(logFile.isFile() && logFile.length()>512*1024)logFile.delete();
  try{
   if(!initializeCharon(builder,logFile.getAbsolutePath(),logDir.getAbsolutePath(),false,false)){
    String log=readLog(logFile);
    String reason=Ikev2Diag.INSTANCE.charonCriticalPluginFailure(log)
     ?"charon no cargó los plugins críticos (socket-default / EAP)"
     :"charon no pudo iniciarse";
    failInit(reason);
    return;
   }
   Ikev2Diag.INSTANCE.clearInitError(this);
   Ikev2Diag.INSTANCE.markSuccessfulStart(this);
   charonUp=true;
   broadcast(Ikev2Vpn.ACTION_READY,0);
   Ikev2Guard.INSTANCE.clearStarting(this);
   initiate(settings());
   while(!stop && !Thread.currentThread().isInterrupted()){
    try{Thread.sleep(1000);}catch(InterruptedException e){break;}
   }
  }catch(Throwable t){
   fail(t);
   updateStatus(STATE_GENERIC_ERROR);
  }finally{
   SimpleFetcher.disable();
   if(charonUp){
    try{deinitializeCharon();}catch(Throwable ignored){}
    charonUp=false;
   }
   if(builder!=null)builder.close();
   pass="";
   if(Ikev2Diag.INSTANCE.lastStatus(this)==STATE_INIT_ERROR)stopSelf();
  }
 }

 private static String readLog(File logFile){
  try{
   if(logFile==null || !logFile.isFile())return "";
   byte[] data=java.nio.file.Files.readAllBytes(logFile.toPath());
   return new String(data,java.nio.charset.StandardCharsets.UTF_8);
  }catch(Throwable ignored){
   return "";
  }
 }

 private void failInit(String reason){
  try{ErrorLog.INSTANCE.add("VPN","ikev2",reason);}catch(Throwable ignored){}
  Ikev2Diag.INSTANCE.writeInitError(this,reason);
  Ikev2Guard.INSTANCE.clearStarting(this);
  broadcast(Ikev2Vpn.ACTION_STATUS,STATE_INIT_ERROR);
 }

 private String settings(){
  return "global {\n"
   +" language = en\n"
   +" mtu = 1400\n"
   +" nat_keepalive = 20\n"
   +"}\n"
   +"connection {\n"
   +" type = ikev2-eap\n"
   +" server = \""+escape(server)+"\"\n"
   +" port = 500\n"
   +" username = \""+escape(user)+"\"\n"
   +" password = \""+escape(pass)+"\"\n"
   +" local_id = \""+escape(user)+"\"\n"
   +" remote_id = \""+escape(remote)+"\"\n"
   +(esp==null?"":" esp_proposal = \""+escape(esp)+"\"\n")
   +"}\n";
 }

 private static String escape(String value){
  return value.replace("\\","\\\\").replace("\"","\\\"");
 }

 /** Called from native code. */
 public void updateStatus(int status){
  Ikev2Diag.INSTANCE.writeStatus(this,status);
  broadcast(Ikev2Vpn.ACTION_STATUS,status);
 }
 public void updateImcState(int value){}
 public void addRemediationInstruction(String xml){}

 private byte[][] getTrustedCertificates(){
  ArrayList<byte[]> certs=new ArrayList<>();
  try{
   KeyStore store=KeyStore.getInstance("AndroidCAStore");
   store.load(null,null);
   Enumeration<String> aliases=store.aliases();
   while(aliases.hasMoreElements()){
    java.security.cert.Certificate cert=store.getCertificate(aliases.nextElement());
    if(cert instanceof X509Certificate){
     byte[] encoded=cert.getEncoded();
     if(encoded!=null)certs.add(encoded);
    }
   }
  }catch(Exception ignored){}
  try{
   byte[][] extra=Ikev2Trust.bundledTrustedCertificates(this);
   if(extra!=null){
    for(byte[] encoded:extra){
     if(encoded!=null && encoded.length>0)certs.add(encoded);
    }
   }
  }catch(Exception ignored){}
  return certs.toArray(new byte[certs.size()][]);
 }

 private byte[][] getUserCertificate(){return new byte[0][];}
 private java.security.PrivateKey getUserKey(){return null;}

 public native boolean initializeCharon(BuilderAdapter builder,String logfile,String appdir,boolean byod,boolean ipv6);
 public native void deinitializeCharon();
 public native void initiate(String config);

 public class BuilderAdapter{
  private VpnService.Builder current;
  private ParcelFileDescriptor tun;
  private final ArrayList<String[]> addresses=new ArrayList<>();
  private final ArrayList<String> dns=new ArrayList<>();
  private final ArrayList<String[]> routes=new ArrayList<>();
  private int mtu=1400;

  private void reset(){
   current=new Builder();
   current.setSession("Mundi IKEv2");
   current.setMtu(mtu);
   try{current.addAllowedApplication(getPackageName());}catch(Exception ignored){}
   Intent open=new Intent(CharonVpnService.this,Main.class);
   int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
   current.setConfigureIntent(PendingIntent.getActivity(CharonVpnService.this,0,open,flags));
   if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)current.setMetered(false);
  }

  public synchronized boolean addAddress(String address,int prefixLength){
   addresses.add(new String[]{address,Integer.toString(prefixLength)});
   return true;
  }
  public synchronized boolean addDnsServer(String address){dns.add(address);return true;}
  public synchronized boolean addRoute(String address,int prefixLength){
   routes.add(new String[]{address,Integer.toString(prefixLength)});
   return true;
  }
  public synchronized boolean addSearchDomain(String domain){
   try{
    if(current==null)reset();
    current.addSearchDomain(domain);
    return true;
   }catch(Exception e){return false;}
  }
  public synchronized boolean setMtu(int value){mtu=value;return true;}

  public synchronized int establish(){return establish(true);}
  public synchronized int establishNoDns(){return establish(false);}

  private int establish(boolean withDns){
   try{
    reset();
    current.setMtu(mtu);
    for(String[] a:addresses)current.addAddress(a[0],Integer.parseInt(a[1]));
    if(withDns)for(String d:dns)current.addDnsServer(d);
    boolean routed=false;
    for(String[] r:routes){
     try{current.addRoute(r[0],Integer.parseInt(r[1]));routed=true;}
     catch(IllegalArgumentException ignored){}
    }
    if(!routed)current.addRoute("0.0.0.0",0);
    close();
    tun=current.establish();
    if(tun==null)return -1;
    int fd=tun.detachFd();
    tun=null;
    return fd;
   }catch(Exception e){
    return -1;
   }
  }

  public synchronized void close(){
   if(tun!=null){try{tun.close();}catch(Exception ignored){} tun=null;}
  }
 }

 private void startAsForeground(){
  Notification notification=notice();
  if(Build.VERSION.SDK_INT>=34){
   startForeground(71,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
  }else{
   startForeground(71,notification);
  }
 }

 private Notification notice(){
  String channel="ikev2";
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
   NotificationChannel ch=new NotificationChannel(channel,"VPN",NotificationManager.IMPORTANCE_LOW);
   getSystemService(NotificationManager.class).createNotificationChannel(ch);
  }
  Notification.Builder b=Build.VERSION.SDK_INT>=Build.VERSION_CODES.O?new Notification.Builder(this,channel):new Notification.Builder(this);
  return b.setContentTitle("Mundi IPTV Player").setContentText("IKEv2").setSmallIcon(android.R.drawable.ic_lock_lock).setOngoing(true).build();
 }

 private void broadcast(String action,int code){
  try{
   Intent intent=new Intent(action).setPackage(getPackageName()).putExtra("code",code);
   sendBroadcast(intent);
  }catch(Throwable ignored){}
 }

 private void fail(Throwable error){
  try{ErrorLog.INSTANCE.add("VPN","ikev2",ErrorLog.INSTANCE.cause(error));}catch(Throwable ignored){}
  Ikev2Diag.INSTANCE.writeStatus(this,STATE_GENERIC_ERROR);
  broadcast(Ikev2Vpn.ACTION_STATUS,STATE_GENERIC_ERROR);
 }

 private void fail(String reason){
  try{ErrorLog.INSTANCE.add("VPN","ikev2",reason);}catch(Throwable ignored){}
  Ikev2Diag.INSTANCE.writeStatus(this,STATE_GENERIC_ERROR);
  broadcast(Ikev2Vpn.ACTION_STATUS,STATE_GENERIC_ERROR);
 }
}
