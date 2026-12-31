package studio.rice.whale;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import android.graphics.Color;

// A test application outside the pet's process. Does not read user data.
public final class Stage extends Activity {
 public void onCreate(Bundle state){
  super.onCreate(state);
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.WHITE);
  TextView status=new TextView(this);status.setTextSize(20);status.setText("Ready");
  root.addView(status,new FrameLayout.LayoutParams(-1,100,Gravity.TOP));
  Button b=new Button(this);b.setText("Target");b.setAllCaps(false);
  root.addView(b,new FrameLayout.LayoutParams(300,120,Gravity.CENTER));
  boolean[] wrong={false};
  b.setOnClickListener(v->status.setText(wrong[0]?"Wrong":b.getTranslationY()>0?"HitMoved":"Hit"));
  Button trap=new Button(this);trap.setText("Decoy");trap.setVisibility(View.GONE);
  root.addView(trap,new FrameLayout.LayoutParams(300,120,Gravity.CENTER));
  trap.setOnClickListener(v->{wrong[0]=true;status.setText("Wrong");});
  Button move=new Button(this);move.setText("Move");move.setAllCaps(false);
  root.addView(move,new FrameLayout.LayoutParams(210,110,Gravity.BOTTOM|Gravity.RIGHT));
  move.setOnClickListener(v->{b.setTranslationY(180);trap.setVisibility(View.VISIBLE);status.setText("Moved");});
  Button popup=new Button(this);popup.setText("Popup");popup.setAllCaps(false);
  root.addView(popup,new FrameLayout.LayoutParams(260,110,Gravity.BOTTOM|Gravity.LEFT));
  popup.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Changed")
   .setMessage("Test only").setPositiveButton("Close",(d,w)->d.dismiss()).show());
  EditText field=new EditText(this);field.setHint("Test input");field.setSingleLine();
  FrameLayout.LayoutParams input=new FrameLayout.LayoutParams(-1,125,Gravity.TOP);
  input.topMargin=148;root.addView(field,input);
  root.setOnTouchListener((v,e)->{
   if(e.getPointerCount()==2)status.setText("Zoom");
   if(e.getAction()==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1)status.setText("Swipe");return true;
  });
  setContentView(root);root.setFocusableInTouchMode(true);root.requestFocus();
 }
}
