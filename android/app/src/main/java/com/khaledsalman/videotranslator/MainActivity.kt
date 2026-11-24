package com.khaledsalman.videotranslator
import android.app.AlertDialog
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity:ComponentActivity(){
 private val ui=Handler(Looper.getMainLooper());private val executor=Executors.newSingleThreadExecutor();private val prefs by lazy{getSharedPreferences("video",0)}
 private val bg=0xff0b182a.toInt();private val mint=0xff67e8c1.toInt();private val faded=0xffbdd3e4.toInt()
 private lateinit var body:LinearLayout;private var display:TextView?=null;private var selection:TextView?=null
 private var video:VideoView?=null;private var caption:TextView?=null;private var parts:List<Segment> = emptyList()
 private var file:Uri?=null;private var name="";private var size=-1L;private var english=false;private var export=""
 private var busy=false;private var closed=false;private var screen="home";private var line="";private var last:JSONObject?=null
 private fun t(ar:String,en:String)=if(english)en else ar
 private val pick=registerForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null){
  file=u;runCatching{contentResolver.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
  name=t("فيديو مختار","Selected video");size=-1
  runCatching{contentResolver.query(u,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use{if(it.moveToFirst()){name=it.getString(0)?:name;size=if(it.isNull(1))-1 else it.getLong(1)}}};selection?.text=name
 }}
 private val saveTxt=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){write(it)}
 private val saveSrt=registerForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")){write(it)}
 override fun onCreate(b:Bundle?){super.onCreate(b);english=prefs.getBoolean("english",false);export=b?.getString("export").orEmpty();val pending=prefs.getString("job","").orEmpty();home();if(pending.isNotEmpty())resumeJob(pending)}
 override fun onSaveInstanceState(b:Bundle){b.putString("export",export);super.onSaveInstanceState(b)}
 override fun onDestroy(){closed=true;ui.removeCallbacksAndMessages(null);video?.stopPlayback();executor.shutdownNow();super.onDestroy()}
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun page(s:String){screen=s;video?.stopPlayback();video=null;caption=null;display=null;selection=null
  val scroll=ScrollView(this).apply{isFillViewport=true;background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xff15304a.toInt(),bg,0xff10283a.toInt()))}
  body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutDirection=if(english)View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL;setPadding(dp(22),dp(20),dp(22),dp(32))};scroll.addView(body);setContentView(scroll)
  if(Build.VERSION.SDK_INT>=35){scroll.setOnApplyWindowInsetsListener{v,i->val r=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(r.left,r.top,r.right,r.bottom);i};scroll.requestApplyInsets()}
 }
 private fun text(s:String,n:Float=16f,c:Int=faded)=TextView(this).apply{text=s;textSize=n;setTextColor(c);setPadding(0,dp(8),0,dp(8));if(n>22)typeface=Typeface.DEFAULT_BOLD;body.addView(this)}
 private fun btn(s:String,main:Boolean=false,f:()->Unit){body.addView(Button(this).apply{text=s;isAllCaps=false;setTextColor(if(main)bg else Color.WHITE);background=GradientDrawable().apply{cornerRadius=dp(14).toFloat();setColor(if(main)mint else 0xff234359.toInt())};setOnClickListener{f()}},LinearLayout.LayoutParams(-1,dp(47)).apply{topMargin=dp(10)})}
 private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
 private fun status(s:String){line=s;ui.post{if(!closed)display?.text=s}}
 private val codes=listOf("ar","en","fr")
 private fun home(){page("home");text("KHALED · AI TOOLS",13f,mint);text(t("مترجم الفيديو الذكي","AI Video Translator"),30f,Color.WHITE);text(t("من الكلام إلى نص وترجمة مؤقتة. لا دبلجة ولا إعادة إنتاج.","Speech to text and timed subtitles. No dubbing or video rendering."))
  btn(t("١ · اختر فيديو من الهاتف","1 · Choose a video")){if(!busy)pick.launch(arrayOf("video/*","application/x-matroska","application/octet-stream"))};selection=text(name.ifBlank{t("لم يُختر فيديو","No video selected")},15f,mint)
  text(t("٢ · لغة الترجمة","2 · Target language"));val choose=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("العربية","English","Français"));setSelection(prefs.getInt("lang",0).coerceIn(0,2));body.addView(this)}
  btn(t("٣ · أرسل الفيديو وابدأ الترجمة","3 · Upload and translate"),true){val u=file;if(u==null)toast(t("اختر فيديو أولًا","Choose a video first"))else if(!busy){prefs.edit().putInt("lang",choose.selectedItemPosition).apply();begin(u,codes[choose.selectedItemPosition])}}
  display=text(line,15f,mint)
  btn(t("سجل الفيديوهات","Video history")){history()};btn(t("إعداد الخادم","Server settings")){settings()};btn(t("English interface","الواجهة العربية")){english=!english;prefs.edit().putBoolean("english",english).apply();home()};btn(t("المهندس خالد سلمان","Engineer Khaled Salman")){about()}
  text(t("الفيديو يُرسل إلى الخادم الذي تختاره. لا يُضمّن هذا الإصدار خادمًا عامًا.","Videos are sent to your configured server. No public server is bundled."),13f);text("© 2027 · Khaled Salman",13f,mint)
 }
 private fun base()=prefs.getString("url",BuildConfig.DEFAULT_SERVER).orEmpty()
 private fun settings(){if(busy){toast(t("انتظر المعالجة الحالية","Wait for the current job"));return};page("settings");text(t("ربط خادم المعالجة","Processing server"),27f,Color.WHITE)
  val u=EditText(this).apply{hint="https://example.onrender.com";setSingleLine();setText(base());inputType=17;body.addView(this)}
  val k=EditText(this).apply{hint=t("رمز الخادم الخاص","Server token");setSingleLine();inputType=129;setText(prefs.getString("token",""));body.addView(this)}
  fun persist():Boolean{val dest=u.text.toString().trim().trimEnd('/');if(!validUrl(dest)){toast(t("أدخل رابط HTTPS صالحًا دون مسار أو رمز داخل الرابط","Enter a valid HTTPS origin without a path or token"));return false};prefs.edit().putString("url",dest).putString("token",k.text.toString().trim()).apply();return true}
  display=text("",15f,mint)
  btn(t("حفظ وفحص الاتصال","Save and test"),true){if(persist()){status(t("جاري الفحص…","Checking…"));executor.execute{try{val d=request("/v1/capabilities");status(t("اتصال ناجح • حد المدة: ","Connected • maximum duration: ")+d.getLong("max_seconds")+" s")}catch(e:Exception){status(error(e))}}}}
  btn(t("عودة","Back")){home()}
 }
 private fun validUrl(s:String)=runCatching{val u=java.net.URI(s);u.scheme=="https"&&u.host!=null&&u.userInfo==null&&(u.path.isNullOrEmpty()||u.path=="/")&&u.query==null&&u.fragment==null}.getOrDefault(false)
 private fun connection(path:String):HttpURLConnection {val base=base();if(!validUrl(base))throw IllegalArgumentException("no_server");return (URL(base+path).openConnection() as HttpURLConnection).apply{connectTimeout=35000;readTimeout=90000;instanceFollowRedirects=false;setRequestProperty("Accept","application/json");val k=prefs.getString("token","").orEmpty();if(k.isNotBlank())setRequestProperty("Authorization","Bearer $k")} }
 private fun result(c:HttpURLConnection):JSONObject{val code=c.responseCode;val stream=if(code in 200..299)c.inputStream else c.errorStream;val raw=stream?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}.orEmpty();if(code !in 200..299){val detail=runCatching{JSONObject(raw).getString("detail")}.getOrDefault("http_$code");throw IllegalStateException(if(code==401)"unauthorized" else detail)};return JSONObject(raw)}
 private fun request(path:String):JSONObject {val c=connection(path);try{return result(c)}finally{c.disconnect()}}
 private fun error(e:Exception):String {val code=e.message.orEmpty();return when {code=="no_server"->t("اضبط رابط خادم HTTPS أولًا","Configure an HTTPS server first");code=="unauthorized"->t("رمز الخادم غير صحيح","Invalid server token");code.startsWith("unsupported_source") -> t("لغة الفيديو غير متاحة للترجمة في هذا الإصدار: ","Unsupported source language: ")+code.substringAfter(':');code in listOf("no_audio","no_speech")->t("لم يوجد كلام أو مسار صوتي قابل للمعالجة","No usable audio or speech detected");code=="duration_limit"||code=="upload_limit"->t("الفيديو يتجاوز حد الحجم أو المدة","Video exceeds size or duration limit");code=="job_expired"->t("انتهت المهمة أو أعيد تشغيل الخادم؛ أعد الرفع","Job expired or the server restarted; upload again");code=="busy_try_later"->t("الخادم مشغول؛ جرّب لاحقًا","Server busy; try later");else->t("تعذرت المعالجة أو الاتصال","Processing or connection failed")}}
 private fun begin(u:Uri,target:String){if(!validUrl(base())){settings();return};busy=true;val title=name;val len=size;val idPayload=JSONObject().put("title",title).put("uri",u.toString());executor.execute{
  try{
   val cap=request("/v1/capabilities");val max=cap.getLong("max_bytes");if(len>max)throw IllegalStateException("upload_limit")
   val c=connection("/v1/jobs?target=$target");try{c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/octet-stream");c.setChunkedStreamingMode(65536)
    val stream=contentResolver.openInputStream(u)?:error("unreadable")
    stream.use{input->c.outputStream.use{out->val buffer=ByteArray(65536);var total=0L;var last=0L;while(true){if(closed)throw InterruptedException();val n=input.read(buffer);if(n<0)break;total+=n;if(total>max)throw IllegalStateException("upload_limit");out.write(buffer,0,n);val now=SystemClock.elapsedRealtime();if(now-last>450){last=now;status(t("رفع الفيديو: ","Uploading: ")+if(len>0)"${(100*total/len).coerceAtMost(100)}%" else "${total/(1024*1024)} MB")}}}}
    idPayload.put("id",result(c).getString("id"));prefs.edit().putString("job",idPayload.toString()).apply()
   }finally{c.disconnect()};poll(idPayload)
  }catch(e:Exception){status(error(e))}finally{busy=false}
 }}
 private fun resumeJob(raw:String){if(busy)return;busy=true;executor.execute{try{poll(JSONObject(raw))}catch(e:Exception){status(error(e))}finally{busy=false}}}
 private fun poll(j:JSONObject){val id=j.getString("id");val start=SystemClock.elapsedRealtime();var retry=0
  while(!closed&&SystemClock.elapsedRealtime()-start<2*60*60*1000L){
   val d=try{request("/v1/jobs/$id").also{retry=0}}catch(e:Exception){if(e.message=="job_expired"||e.message=="unauthorized"){prefs.edit().remove("job").apply();throw e};if(++retry>8)throw e;Thread.sleep(6000);continue}
   when(d.getString("status")){
    "error"->{prefs.edit().remove("job").apply();throw IllegalStateException(d.getString("error"))}
    "done"->{val r=d.getJSONObject("result").put("title",j.getString("title")).put("uri",j.optString("uri"));val dir=File(filesDir,"history").apply{mkdirs()};File(dir,"${System.currentTimeMillis()}.json").writeText(r.toString());dir.listFiles()?.sortedByDescending{it.name}?.drop(35)?.forEach{it.delete()};prefs.edit().remove("job").apply();ui.post{if(!closed)show(r)};return}
    else->{val stage=when(d.optString("stage")){"audio"->t("استخراج الصوت","Extracting audio");"transcribing"->t("التعرف على الكلام","Recognizing speech");"translating"->t("الترجمة","Translating");else->t("في قائمة الانتظار","Queued")};status("$stage · ${d.optInt("progress")}%")}
   };Thread.sleep(4000)
  }
  if(!closed)status(t("انتهت مهلة الانتظار؛ أغلق التطبيق وافتحه لاستئناف التحقق","Polling paused; reopen to resume"))
 }
 private fun history(){page("history");text(t("سجل الفيديوهات","Video history"),28f,Color.WHITE);btn(t("عودة","Back")){home()};if(!busy&&prefs.contains("job"))btn(t("استئناف متابعة المهمة","Resume job tracking")){home();resumeJob(prefs.getString("job","").orEmpty())}
  val entries=File(filesDir,"history").listFiles()?.sortedByDescending{it.name}.orEmpty();if(entries.isEmpty())text(t("لا توجد نتائج محفوظة","No saved results"));for(f in entries.take(35)){val j=runCatching{JSONObject(f.readText())}.getOrNull()?:continue;btn(j.optString("title")+" • "+j.optString("target")){show(j)};btn(t("حذف من السجل","Delete local entry")){f.delete();history()}}
 }
 private fun plain()=parts.joinToString("\n\n"){"${stamp(it.start)}\n${it.original}\n${it.translated}"}
 private fun show(r:JSONObject){page("result");last=r;val a=r.getJSONArray("segments");parts=(0 until a.length()).map{val x=a.getJSONObject(it);Segment(x.getLong("start_ms"),x.getLong("end_ms"),x.getString("original"),x.getString("translation"))}.sortedBy{it.start}
  text(r.optString("title"),25f,Color.WHITE);text(t("اللغة المكتشفة: ","Detected language: ")+r.optString("source")+" → "+r.optString("target"),16f,mint)
  btn(t("شاهد الفيديو مع الترجمة","Play video with subtitles"),true){player(r)}
  btn(t("نسخ الترجمة","Copy translation")){val clip=getSystemService(ClipboardManager::class.java);clip.setPrimaryClip(ClipData.newPlainText("translation",parts.joinToString("\n"){it.translated}));toast(t("تم النسخ","Copied"))}
  btn(t("حفظ TXT","Save TXT")){export=plain();saveTxt.launch("translation.txt")};btn(t("حفظ SRT","Save SRT")){export=srt(parts);saveSrt.launch("translation.srt")};btn(t("عودة للرئيسية","Back to home")){home()}
  val b=text(plain(),16f,Color.WHITE);b.setTextIsSelectable(true)
 }
 private fun write(u:Uri?){if(u==null)return;try{contentResolver.openOutputStream(u,"wt")?.use{it.write(export.toByteArray(Charsets.UTF_8))}?:error("stream");toast(t("تم الحفظ","Saved"))}catch(_:Exception){toast(t("تعذر حفظ الملف","Couldn't save file"))}}
 private fun player(r:JSONObject){page("player");val v=VideoView(this);video=v;body.addView(v,LinearLayout.LayoutParams(-1,dp(228)));caption=text("",21f,Color.WHITE);val control=MediaController(this);control.setAnchorView(v);v.setMediaController(control);v.setOnErrorListener{_,_,_->toast(t("ملف الفيديو غير متاح أو ترميزه لا يعمل على الهاتف","Local video unavailable or codec not supported"));true};v.setVideoURI(Uri.parse(r.optString("uri")));v.start();btn(t("رجوع إلى النص","Back to transcript")){show(r)}
  val tick=object:Runnable{override fun run(){if(video!==v||closed)return;caption?.text=active(parts,v.currentPosition.toLong())?.translated.orEmpty();ui.postDelayed(this,160)}};ui.post(tick)
 }
 private fun about(){page("about");text("المهندس خالد سلمان",28f,Color.WHITE);val i=ImageView(this).apply{assets.open("engineer.jpg").use{setImageDrawable(android.graphics.drawable.Drawable.createFromStream(it,null))};scaleType=ImageView.ScaleType.CENTER_CROP};body.addView(i,LinearLayout.LayoutParams(-1,dp(290)));text(t("هندسة حلول الذكاء الاصطناعي وتطوير التطبيقات والأنظمة.","AI solutions engineering and application development."));text("الملكية الفكرية · المهندس خالد سلمان © 2027");btn(t("عودة","Back")){home()}}
 @Deprecated("Back") override fun onBackPressed(){if(screen=="player")last?.let{show(it)} else if(screen!="home")home() else super.onBackPressed()}
}
