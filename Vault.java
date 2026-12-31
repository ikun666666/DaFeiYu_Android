package studio.rice.whale;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Vault {
 private final SharedPreferences prefs;
 private static final String ALIAS="whale.deepseek.v1";
 Vault(Context c){prefs=c.getSharedPreferences("vault",0);}
 boolean configured(){return prefs.contains("sealed");}
 private SecretKey key(boolean create)throws Exception{
  KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
  if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
  if(!create)throw new IllegalStateException();
  KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
  return g.generateKey();
 }
 void save(String text)throws Exception{save("sealed",text);}
 boolean has(String item){return prefs.contains(item);}
 void remove(String item){prefs.edit().remove(item).apply();}
 void save(String item,String text)throws Exception{
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));
  String data=Base64.encodeToString(c.getIV(),2)+"."+Base64.encodeToString(c.doFinal(text.getBytes("UTF-8")),2);
  if(!prefs.edit().putString(item,data).commit())throw new IllegalStateException();
 }
 String read()throws Exception{return read("sealed");}
 String read(String item)throws Exception{
  String[] a=prefs.getString(item,"").split("[.]");
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(a[0],2)));
  return new String(c.doFinal(Base64.decode(a[1],2)),"UTF-8");
 }
 void clear(){prefs.edit().remove("sealed").apply();}
}
