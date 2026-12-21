package edu.spp.service;
import java.util.*;
/** Small RFC4180 reader. Quoted commas, CRLF and escaped quotes are supported. */
public final class Csv {
    private Csv() {}
    public record Row(int line,List<String> cells) {}
    public static List<Row> parse(String text) {
        if(text.startsWith("\uFEFF"))text=text.substring(1);
        var result=new ArrayList<Row>();var cells=new ArrayList<String>();var cell=new StringBuilder();boolean quoted=false;int line=1,start=1;
        for(int i=0;i<text.length();i++){char c=text.charAt(i);if(c=='"'){if(quoted&&i+1<text.length()&&text.charAt(i+1)=='"'){cell.append('"');i++;}else quoted=!quoted;}
            else if(c==','&&!quoted){cells.add(cell.toString().trim());cell.setLength(0);}
            else if(c=='\n'&&!quoted){cells.add(cell.toString().trim());if(cells.stream().anyMatch(s->!s.isBlank()))result.add(new Row(start,List.copyOf(cells)));cells.clear();cell.setLength(0);line++;start=line;}
            else if(c!='\r'){cell.append(c);if(c=='\n')line++;}}
        if(quoted)throw new ApiException(400,"INVALID_CSV","Unclosed quoted field",List.of(Map.of("line",start,"message","Unclosed quoted field")));
        if(cell.length()>0||!cells.isEmpty()){cells.add(cell.toString().trim());result.add(new Row(start,List.copyOf(cells)));}return result;
    }
    public static String exportCell(Object value){String s=Objects.toString(value,"");if(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0)s="'"+s;return '"'+s.replace("\"","\"\"")+'"';}
}
