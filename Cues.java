package studio.rice.whale;
import java.util.*;

final class Cues {
 static final class Part {
  final int from,to;
  final String text;
  Part(String source,int a,int b){
   from=a;to=b;text=source.substring(a,b);
  }
 }
 static List<Part> split(String text){
  List<Part> pieces=new ArrayList<>();
  int start=0;
  while(start<text.length()){
   while(start<text.length()&&Character.isWhitespace(text.charAt(start)))start++;
   if(start==text.length())break;
   int i=start,mid=-1,space=-1;
   while(i<text.length()){
    int cp=text.codePointAt(i);i+=Character.charCount(cp);
    if(Character.isWhitespace(cp))space=i;
    if("，、,:：".indexOf(cp)>=0)mid=i;
    boolean period=cp=='.'&&(i==text.length()||Character.isWhitespace(text.charAt(i)));
    if((period||"。！？!?；;\n".indexOf(cp)>=0)&&i-start>=10){
     while(i<text.length()&&"。！？”’…!?）」。".indexOf(text.charAt(i))>=0)i++;
     break;
    }
    if(i-start>=44&&mid>=start+18){i=mid;break;}
    if(i-start>=64){if(space>=start+20)i=space;break;}
   }
   int end=i;
   while(end>start&&Character.isWhitespace(text.charAt(end-1)))end--;
   if(end>start&&text.substring(start,end).codePoints().anyMatch(Character::isLetterOrDigit))
    pieces.add(new Part(text,start,end));
   start=i;
  }
  return pieces;
 }
 static final class Clock {
  final ArrayDeque<Mark> marks=new ArrayDeque<>();
  void mark(int frame,Part p){marks.addLast(new Mark(frame,p));}
  Part advance(int played){
   Part next=null;
   while(!marks.isEmpty()&&marks.peekFirst().frame<played)next=marks.removeFirst().part;
   return next;
  }
  static final class Mark{
   final int frame;final Part part;
   Mark(int f,Part p){frame=f;part=p;}
  }
 }
}
