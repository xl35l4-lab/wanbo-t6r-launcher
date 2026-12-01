package com.wanbo.safelauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var clock: TextView
    private lateinit var root: LinearLayout
    private var apps = listOf<ResolveInfo>()
    private val colors = intArrayOf(0xff101c35.toInt(), 0xff102b26.toInt(), 0xff292039.toInt())
    private val tick = object : Runnable {
        override fun run() {
            if (::clock.isInitialized) clock.text = SimpleDateFormat("yyyy/MM/dd  EEEE  HH:mm", Locale.TAIWAN).format(Date())
            handler.postDelayed(this, 1000)
        }
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.decorView.systemUiVisibility = 5894
        render()
    }
    override fun onStart() { super.onStart(); handler.removeCallbacks(tick); tick.run() }
    override fun onStop() { handler.removeCallbacks(tick); super.onStop() }
    private fun favorites(): MutableList<String> = prefs.getString("favorites", null)?.split("|")?.filter { it.isNotEmpty() }?.toMutableList()
        ?: apps.take(5).map { it.activityInfo.packageName }.toMutableList()
    private fun save(list: List<String>) { prefs.edit().putString("favorites", list.joinToString("|")).apply(); render() }
    private fun label(s: String, size: Float) = TextView(this).apply { text=s; textSize=size; setTextColor(Color.WHITE) }
    private fun launch(app: ResolveInfo) {
        try { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setClassName(app.activityInfo.packageName, app.activityInfo.name)) }
        catch(e: Exception) { toast("無法開啟應用程式") }
    }
    private fun toast(s: String) = Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    private fun tile(s: String, app: ResolveInfo? = null, action: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; isFocusable=true; isClickable=true
            setPadding(dp(8),dp(8),dp(8),dp(8))
            fun paint(f: Boolean) { background=GradientDrawable().apply { setColor(if(f) 0xff416da8.toInt() else 0xff26364d.toInt()); cornerRadius=dp(10).toFloat(); if(f) setStroke(dp(3),Color.WHITE) } }
            paint(false); setOnFocusChangeListener { _, f -> paint(f) }
            if(app != null) addView(ImageView(this@MainActivity).apply { setImageDrawable(app.loadIcon(packageManager)) }, LinearLayout.LayoutParams(dp(42),dp(42)))
            addView(label(s,16f).apply { gravity=Gravity.CENTER; maxLines=2 })
            setOnClickListener { action() }
        }
    }
    private fun row(parent: LinearLayout, title: String, cards: List<View>, height: Int) {
        parent.addView(label(title,19f).apply { setPadding(0,dp(12),0,dp(6)) })
        val line=LinearLayout(this)
        cards.forEach { line.addView(it, LinearLayout.LayoutParams(dp(150),dp(height)).apply { marginEnd=dp(10) }) }
        parent.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled=false; isFocusable=false; addView(line) })
    }
    private fun render() {
        apps=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),0)
            .filter { it.activityInfo.packageName != packageName }.distinctBy { it.activityInfo.packageName }.sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        val frame=FrameLayout(this)
        frame.setBackgroundColor(colors[prefs.getInt("color",0).coerceIn(0,colors.lastIndex)])
        val file=File(filesDir,"wallpaper.jpg")
        if(file.exists()) {
            val bitmap=BitmapFactory.decodeFile(file.path)
            if(bitmap!=null) frame.addView(ImageView(this).apply { setImageBitmap(bitmap); scaleType=ImageView.ScaleType.CENTER_CROP; alpha=.38f },FrameLayout.LayoutParams(-1,-1))
        }
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(24),dp(16),dp(24),dp(12)) }
        frame.addView(root,FrameLayout.LayoutParams(-1,-1))
        root.addView(label("WANBO  •  我的首頁",26f))
        clock=label(SimpleDateFormat("yyyy/MM/dd  EEEE  HH:mm",Locale.TAIWAN).format(Date()),16f); root.addView(clock)
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val fav=favorites().mapNotNull { id -> apps.find { it.activityInfo.packageName==id } }
        row(body,"我的最愛",fav.map { a -> tile(a.loadLabel(packageManager).toString(),a){launch(a)} } + tile("編輯最愛"){editFavorites()},100)
        row(body,"快捷工具",listOf(tile("系統設定"){settingsMenu()},tile("更換背景"){backgroundMenu()},tile("原廠桌面"){safeStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}),64)
        row(body,"所有應用程式",apps.map { a -> tile(a.loadLabel(packageManager).toString(),a){launch(a)} },100)
        root.addView(ScrollView(this).apply { isFocusable=false; addView(body) },LinearLayout.LayoutParams(-1,0,1f))
        root.addView(label("V${packageManager.getPackageInfo(packageName, 0).versionName} • Home 返回原廠桌面 • 返回鍵離開",13f))
        setContentView(frame)
    }
    private fun safeStart(intent: Intent) { try { startActivity(intent) } catch(e: Exception){toast("無法開啟，請使用原廠桌面")} }

    private fun settingsMenu() {
        val items = arrayOf(
            "完整系統設定",
            "Wi-Fi 網路",
            "藍牙設定",
            "聲音設定",
            "顯示設定",
            "應用程式管理",
            "日期與時間",
            "裝置資訊"
        )

        val actions = arrayOf(
            Settings.ACTION_SETTINGS,
            Settings.ACTION_WIFI_SETTINGS,
            Settings.ACTION_BLUETOOTH_SETTINGS,
            Settings.ACTION_SOUND_SETTINGS,
            Settings.ACTION_DISPLAY_SETTINGS,
            Settings.ACTION_APPLICATION_SETTINGS,
            Settings.ACTION_DATE_SETTINGS,
            Settings.ACTION_DEVICE_INFO_SETTINGS
        )

        AlertDialog.Builder(this)
            .setTitle("系統設定")
            .setItems(items) { _, index ->
                if (actions[index] == Settings.ACTION_BLUETOOTH_SETTINGS) {
                    try {
                        startActivity(
                            Intent().setClassName(
                                "com.android.tv.settings",
                                "com.android.tv.settings.accessories.AddAccessoryActivity"
                            )
                        )
                    } catch (e: Exception) {
                        safeStart(Intent(actions[index]))
                    }
                } else {
                    safeStart(Intent(actions[index]))
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun editFavorites() {
        val list=favorites()
        AlertDialog.Builder(this).setTitle("編輯最愛").setItems(arrayOf("新增或移除","調整順序")) { _, which ->
            if(which==0) {
                val checked=apps.map { list.contains(it.activityInfo.packageName) }.toBooleanArray()
                AlertDialog.Builder(this).setTitle("選擇常用 App").setMultiChoiceItems(apps.map { it.loadLabel(packageManager).toString() }.toTypedArray(),checked){_,i,b->checked[i]=b}
                    .setPositiveButton("儲存"){_,_-> val selected=apps.filterIndexed { i,_->checked[i] }.map { it.activityInfo.packageName }; save(list.filter { it in selected }+selected.filter { it !in list }) }.setNegativeButton("取消",null).show()
            } else {
                val available=list.filter { id -> apps.any { it.activityInfo.packageName==id } }.toMutableList()
                AlertDialog.Builder(this).setTitle("選擇要移到最前面的 App").setItems(available.map { id -> apps.first { it.activityInfo.packageName==id }.loadLabel(packageManager).toString() }.toTypedArray()){_,i-> val id=available.removeAt(i); available.add(0,id); save(available) }.setNegativeButton("取消",null).show()
            }
        }.show()
    }
    private fun backgroundMenu() {
        AlertDialog.Builder(this).setTitle("桌面背景").setItems(arrayOf("深藍","墨綠","深紫","選擇本機圖片")){_,i->
            if(i<3){File(filesDir,"wallpaper.jpg").delete(); prefs.edit().putInt("color",i).apply(); render()}
            else try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),42) } catch(e:Exception){toast("此裝置沒有圖片選擇器")}
        }.show()
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=42 || resultCode!=RESULT_OK) return
        val uri=data?.data ?: return
        try {
            val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) }
            require(opts.outWidth>0 && opts.outHeight>0)
            var sample=1
            while(maxOf(opts.outWidth,opts.outHeight)/sample>1920) sample*=2
            val bitmap=contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize=sample }) } ?: error("image")
            val temp=File(filesDir,"wallpaper.tmp")
            temp.outputStream().use { require(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,it)) }
            bitmap.recycle()
            require(temp.renameTo(File(filesDir,"wallpaper.jpg")))
            render()
        } catch(e:Exception){toast("無法載入圖片")}
    }
}
