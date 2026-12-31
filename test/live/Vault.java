package studio.rice.whale;

// Only compiled by test/simulation/run.sh --live. Never writes credentials.
final class Vault {
 String token;
 Vault(android.content.Context ignored){}
 boolean configured(){return token!=null;}
 String read(){return token;}
 String read(String item){throw new UnsupportedOperationException();}
 boolean has(String item){return false;}
 void save(String text){throw new UnsupportedOperationException();}
 void save(String item,String text){throw new UnsupportedOperationException();}
 void clear(){token=null;}
 void remove(String item){}
}
