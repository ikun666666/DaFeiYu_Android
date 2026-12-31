package studio.rice.whale;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

// Read selected public OOXML parts only. Never resolve URLs, evaluate formulas,
// expand entities, unzip to disk or run embedded code.
final class Office {
 static final int CAP=96000;
 static final String W="http://schemas.openxmlformats.org/wordprocessingml/2006/main";
 static final String X="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
 static final String R="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
 static final String XML="<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
 static final String MIME="application/vnd.openxmlformats-officedocument.";
 static String mime(String ext){
  switch(ext){
   case "docx":return MIME+"wordprocessingml.document";
   case "xlsx":return MIME+"spreadsheetml.sheet";
   case "csv":return "text/csv";
   case "html":return "text/html";
   case "js":return "application/javascript";
   case "md":return "text/markdown";
   default:return "text/plain";
  }
 }
 static String text(byte[] bytes)throws Deep.Failure{
  try{
   Charset encoding=bytes.length>=2&&(bytes[0]==-1&&bytes[1]==-2||bytes[0]==-2&&bytes[1]==-1)?StandardCharsets.UTF_16:StandardCharsets.UTF_8;
   return checked(encoding.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().replaceFirst("^\\uFEFF",""));
  }catch(CharacterCodingException bad){throw new Deep.Failure("请把文本另存为 UTF-8 或带标记的 UTF-16。");}
 }
 static String checked(String s)throws Deep.Failure{
  if(s.trim().isEmpty())throw new Deep.Failure("没读到正文，扫描件或图片需要文字识别。");
  if(s.length()>CAP)throw new Deep.Failure("正文超过 96000 字，请分段或按页另存，未截断发送。");
  if(Pattern.compile("sk-[a-zA-Z0-9_-]{12,}").matcher(s).find())throw new Deep.Failure("文档可能含 API 密钥，已暂停处理。");
  return s;
 }
 static String read(MediaApi.FileData f)throws Deep.Failure{
  if(!f.ext.matches("docx|pptx|xlsx"))return text(f.bytes);
  try{
   Map<String,byte[]> parts=new HashMap<>();int budget=20<<20,entries=0;
   try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(f.bytes))){
    ZipEntry entry;byte[] chunk=new byte[8192];
    while((entry=zip.getNextEntry())!=null){
     if(++entries>2048)throw new IOException();
     String path=entry.getName();
     boolean keep=path.matches("word/document.xml|ppt/slides/slide[0-9]{1,5}\\.xml|xl/(?:sharedStrings|workbook|worksheets/sheet[0-9]{1,5})\\.xml|xl/_rels/workbook.xml.rels");
     ByteArrayOutputStream value=keep?new ByteArrayOutputStream():null;
     int n;
     while((n=zip.read(chunk))>=0){
      if((budget-=n)<0)throw new Deep.Failure("文档解压内容超过 20 MiB，请精简图片或拆分文件。");
      if(keep)value.write(chunk,0,n);
     }
     if(keep&&parts.put(path,value.toByteArray())!=null)throw new IOException();
    }
   }
   Parser p=new Parser();
   if(f.ext.equals("docx"))p.read(parts.get("word/document.xml"),"doc");
   else if(f.ext.equals("pptx")){
    for(String path:ordered(parts,"ppt/slides/slide")){p.append("【幻灯片 "+number(path)+"】\n");p.read(parts.get(path),"slide");}
   }else{
    p.read(parts.get("xl/sharedStrings.xml"),"strings");
    p.read(parts.get("xl/_rels/workbook.xml.rels"),"rels");
    p.read(parts.get("xl/workbook.xml"),"book");
    if(p.sheets.isEmpty())for(String path:ordered(parts,"xl/worksheets/sheet"))p.sheets.put(path,"工作表 "+number(path));
    for(Map.Entry<String,String> e:p.sheets.entrySet()){
     if(!parts.containsKey(e.getKey()))throw new IOException();
     p.append("【"+e.getValue()+"】\n");p.read(parts.get(e.getKey()),"sheet");
    }
   }
   return checked(p.out.toString().trim());
  }catch(Deep.Failure ex){throw ex;}
  catch(Exception bad){throw new Deep.Failure("本机无法解析这份 Office 文件，请检查格式、密码和大小。");}
 }
 static int number(String path){return Integer.parseInt(path.replaceAll("[^0-9]",""));}
 static List<String> ordered(Map<String,byte[]> map,String prefix){
  List<String> names=new ArrayList<>();
  for(String p:map.keySet())if(p.startsWith(prefix))names.add(p);
  names.sort(Comparator.comparingInt(Office::number));return names;
 }
 static final class Parser extends DefaultHandler{
  String part,type;
  boolean capture;
  StringBuilder out=new StringBuilder(),value=new StringBuilder();
  List<String> strings=new ArrayList<>();
  Map<String,String> relations=new HashMap<>(),sheets=new LinkedHashMap<>();
  int col,depth;
  void read(byte[] raw,String kind)throws Exception{
   if(raw==null)return;
   // Require UTF-8 and reject declarations before invoking either Android or JVM SAX.
   String xml=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString();
   if(xml.indexOf('\0')>=0||xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IOException();
   SAXParserFactory f=SAXParserFactory.newInstance();f.setNamespaceAware(true);
   f.setFeature("http://xml.org/sax/features/external-general-entities",false);
   f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
   part=kind;capture=false;depth=0;
   f.newSAXParser().parse(new InputSource(new StringReader(xml)),this);
  }
  public InputSource resolveEntity(String id,String uri)throws SAXException{throw new SAXException("external entity");}
  void append(String s)throws SAXException{if(out.length()+s.length()>CAP)throw new SAXException("length");out.append(s);}
  public void startElement(String uri,String n,String q,Attributes a)throws SAXException{
   if(++depth>96)throw new SAXException("depth");
   if(part.equals("doc")||part.equals("slide")){
    if(n.equals("t"))capture=true;
    if(n.equals("tab"))append("\t");
    if(n.equals("br"))append("\n");
    return;
   }
   if(n.equals("Relationship")&&a.getValue("Target")!=null){
    String link=a.getValue("Target").replaceFirst("^/?(?:xl/)?","xl/");
    if(link.startsWith("xl/worksheets/"))relations.put(a.getValue("Id"),link);
   }
   if(n.equals("sheet")){
    String link=relations.get(a.getValue(R,"id"));
    if(link!=null)sheets.put(link,a.getValue("name"));
   }
   if(n.equals("row")){col=0;if(a.getValue("r")!=null)append(a.getValue("r")+" | ");}
   if(n.equals("c")||n.equals("si")){
    if(n.equals("c")){
     type=a.getValue("t");String r=a.getValue("r");int k=0;
     if(r!=null)for(int j=0;j<Math.min(r.length(),3)&&r.charAt(j)>='A'&&r.charAt(j)<='Z';j++)k=k*26+r.charAt(j)-64;
     if(k>1024)throw new SAXException("columns");
     if(col>0)append("\t");
     while(++col<k)append("\t");
    }
    value.setLength(0);
   }
   if(n.equals("t")||n.equals("v"))capture=true;
  }
  public void characters(char[] c,int i,int n)throws SAXException{
   if(!capture)return;
   if(part.equals("doc")||part.equals("slide"))append(new String(c,i,n));
   else{if(value.length()+n>CAP)throw new SAXException("length");value.append(c,i,n);}
  }
  public void endElement(String uri,String n,String q)throws SAXException{
   depth--;
   if(n.equals("t")||n.equals("v"))capture=false;
   if(part.equals("doc")||part.equals("slide")){
    if(n.equals("p"))append("\n");
    if(n.equals("tc")){if(out.length()>0&&out.charAt(out.length()-1)=='\n')out.setLength(out.length()-1);append("\t");}
    if(n.equals("tr"))append("\n");
   }else if(n.equals("si")){if(strings.size()>100000)throw new SAXException("strings");strings.add(value.toString());}
   else if(n.equals("c")){
    String val=value.toString();
    if("s".equals(type)&&!val.isEmpty())val=strings.get(Integer.parseInt(val));
    if("b".equals(type))val=val.equals("1")?"TRUE":"FALSE";
    append(val);
   }else if(n.equals("row"))append("\n");
  }
 }
 private static String xml(String s){
  return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]","").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
 }
 static void part(ZipOutputStream z,String path,String text)throws IOException{
  z.putNextEntry(new ZipEntry(path));z.write((XML+text).getBytes(StandardCharsets.UTF_8));z.closeEntry();
 }
 private static String rel(String type,String path){
  return "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\""+R+"/"+type+"\" Target=\""+path+"\"/></Relationships>";
 }
 static byte[] export(String ext,String body)throws IOException{
  if(!ext.matches("docx|xlsx"))return ((ext.equals("csv")?"\ufeff":"")+body).getBytes(StandardCharsets.UTF_8);
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(bytes)){
   boolean doc=ext.equals("docx");
   String root=doc?"word/document.xml":"xl/workbook.xml";
   part(z,"[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/"+root+"\" ContentType=\""+mime(ext)+".main+xml\"/>"+(doc?"":"<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\""+MIME+"spreadsheetml.worksheet+xml\"/>")+"</Types>");
   part(z,"_rels/.rels",rel("officeDocument",root));
   String[] lines=body.replace("\r","").split("\n",-1);
   StringBuilder b=new StringBuilder();
   if(doc){
    b.append("<w:document xmlns:w=\""+W+"\"><w:body>");
    for(int i=0;i<lines.length;i++){
     String line=lines[i];boolean head=line.matches("^#{1,4} .+");
     if(head)line=line.replaceFirst("^#+ ","");
     b.append("<w:p><w:pPr><w:spacing w:after=\"140\" w:line=\"360\"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii=\"Calibri\" w:eastAsia=\"微软雅黑\"/>");
     b.append(head?"<w:b/><w:color w:val=\"284875\"/><w:sz w:val=\"30\"/>":"<w:sz w:val=\"22\"/>");
     b.append("</w:rPr><w:t xml:space=\"preserve\">").append(xml(line).replace("\t","</w:t><w:tab/><w:t xml:space=\"preserve\">")).append("</w:t></w:r></w:p>");
    }
    part(z,root,b.append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/></w:sectPr></w:body></w:document>").toString());
   }else{
    part(z,root,"<workbook xmlns=\""+X+"\" xmlns:r=\""+R+"\"><sheets><sheet name=\"工作表1\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
    part(z,"xl/_rels/workbook.xml.rels",rel("worksheet","worksheets/sheet1.xml"));
    b.append("<worksheet xmlns=\""+X+"\"><cols><col min=\"1\" max=\"128\" width=\"22\" customWidth=\"1\"/></cols><sheetData>");
    for(int i=0;i<lines.length;i++){
     b.append("<row r=\"").append(i+1).append("\">");
     String[] cells=lines[i].split("\t",-1);
     if(cells.length>1024||lines.length>16000)throw new IOException();
     int col=0;
     for(String cell:cells){
      String ref="";int index=++col;
      while(index>0){index--;ref=(char)('A'+index%26)+ref;index/=26;}
      b.append("<c r=\"").append(ref).append(i+1);
      if(cell.matches("-?(0|[1-9][0-9]{0,12})(\\.[0-9]{1,10})?"))b.append("\" t=\"n\"><v>").append(cell).append("</v></c>");
      else b.append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(xml(cell)).append("</t></is></c>");
     }
     b.append("</row>");
    }
    part(z,"xl/worksheets/sheet1.xml",b.append("</sheetData></worksheet>").toString());
   }
  }
  return bytes.toByteArray();
 }
}
