package studio.rice.whale;
import java.nio.file.*;
public class ServePage {
 public static void main(String[] args)throws Exception{
  try(Preview p=new Preview(Preview.validate(Files.readString(Paths.get(args[0]))))){
   System.out.println(p.url);System.in.read();
  }
 }
}
