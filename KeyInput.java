package studio.rice.whale;

final class KeyInput {
 static String parse(CharSequence raw){
  if(raw==null||raw.length()>256)return null;
  String key=raw.toString().trim();
  return key.matches("sk-[a-zA-Z0-9_-]{12,180}")?key:null;
 }
}
