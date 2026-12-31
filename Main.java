package studio.rice.whale;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.widget.*;
import android.view.*;
import android.provider.Settings;
import android.net.Uri;
public class Main extends Activity {
 boolean waiting;
 public void onCreate(Bundle b){
  super.onCreate(b);
  if(Settings.canDrawOverlays(this)){launch();return;}
  LinearLayout l=new LinearLayout(this);
  l.setOrientation(1); l.setGravity(Gravity.CENTER);
  l.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xffd6f6ff,0xfff9fcff}));
  ImageView v=new ImageView(this); v.setImageResource(R.drawable.rice);
  l.addView(v,new LinearLayout.LayoutParams(-1,0,1));
  TextView t=new TextView(this); t.setText("点我，带我去桌面吧！\n请为「大肥鱼」开启悬浮窗权限");
  t.setGravity(Gravity.CENTER);t.setTextColor(0xff214a82);t.setTextSize(17);
  l.addView(t);int d=(int)getResources().getDisplayMetrics().density;
  l.setPadding(20*d,48*d,20*d,64*d);
  l.setOnClickListener(x->{
   waiting=true;
   try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
   catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
  });setContentView(l);
 }
 protected void onResume(){super.onResume();if(waiting&&Settings.canDrawOverlays(this))launch();}
 void launch(){startForegroundService(new Intent(this,Pet.class).setAction("restore"));finish();}
}
