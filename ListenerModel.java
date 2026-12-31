package studio.rice.whale;
import android.content.res.AssetManager;
import com.k2fsa.sherpa.onnx.*;
import java.io.*;
import java.util.*;

final class ListenerModel {
 final AssetManager assets;
 KeywordSpotter spot;
 SpeakerEmbeddingExtractor encoder;
 final Map<Character,String> phones=new HashMap<>();
 ListenerModel(AssetManager a){assets=a;}
 synchronized String tokens(String word)throws IOException{
  if(phones.isEmpty())try(BufferedReader r=new BufferedReader(new InputStreamReader(assets.open("kws/phones.txt"),"UTF-8"))){
   String s;while((s=r.readLine())!=null)phones.put(s.charAt(0),s.substring(2));
  }
  if(word.length()<3||word.length()>8)throw new IOException();
  StringJoiner result=new StringJoiner(" ");
  for(char c:word.toCharArray()){
   String t=phones.get(c);if(t==null)throw new IOException();result.add(t);
  }
  return result.toString();
 }
 OnlineStream start(String words){
  if(spot==null){
   KeywordSpotterConfig cfg=new KeywordSpotterConfig();
   OnlineModelConfig model=cfg.getModelConfig();
   model.setTransducer(new OnlineTransducerModelConfig("kws/encoder.onnx","kws/decoder.onnx","kws/joiner.onnx"));
   model.setTokens("kws/tokens.txt");model.setNumThreads(1);model.setModelType("zipformer2");
   cfg.setKeywordsFile("kws/base.txt");cfg.setKeywordsScore(1.5f);cfg.setKeywordsThreshold(.28f);
   spot=new KeywordSpotter(assets,cfg);
  }
  return spot.createStream(words);
 }
 String check(OnlineStream stream,float[] buf){
  stream.acceptWaveform(buf,16000);
  while(spot.isReady(stream)){
   spot.decode(stream);
   String word=spot.getResult(stream).getKeyword();
   if(!word.isEmpty()){spot.reset(stream);return word;}
  }
  return "";
 }
 float[] embed(float[] samples)throws IOException{
  if(encoder==null)encoder=new SpeakerEmbeddingExtractor(assets,new SpeakerEmbeddingExtractorConfig("kws/speaker.onnx",2,false,"cpu"));
  OnlineStream s=encoder.createStream();
  try{
   s.acceptWaveform(samples,16000);s.inputFinished();
   if(!encoder.isReady(s))throw new IOException();
   return encoder.compute(s);
  }finally{s.release();}
 }
 void release(){
  if(spot!=null)spot.release();spot=null;
  if(encoder!=null)encoder.release();encoder=null;
 }
}
