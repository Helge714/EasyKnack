package com.vin.easyknack.formula;

import java.util.*;

/** Tolerant statement layout shared by Enter and Format, including braceless bodies. */
final class FormulaIndentation {
    private static final Set<String> CONTROL=Set.of("if","for","while","switch","return");
    private static final Set<String> OPERATORS=Set.of("+","-","*","/","%","=","+=","-=","*=","/=",
        "==","!=","<",">","<=",">=","&&","||","?",":");
    private final String source;
    private final List<FormulaEditorSymbols.Token> tokens=new ArrayList<>();
    private final Map<Integer,Integer> lines=new HashMap<>();
    private int at,next;private boolean pending;
    private FormulaIndentation(String source){
        this.source=source;var matcher=FormulaEditorSymbols.LEXER.matcher(source);
        while(matcher.find())if(!matcher.group().startsWith("//"))tokens.add(new FormulaEditorSymbols.Token(matcher.group(),matcher.start(),matcher.end()));
        while(at<tokens.size()){int before=at;statement(0,0);if(at==before)at++;}
    }
    static int next(String source){return new FormulaIndentation(source).next;}
    static String format(String source,int width){
        var layout=new FormulaIndentation(source);var result=new StringBuilder();String[] rows=source.split("\n",-1);int offset=0,previous=0;
        var parentheses=new ArrayDeque<Boolean>();
        String previousToken="";
        for(int i=0;i<rows.length;i++){
            String row=spacing(rows[i],parentheses,previousToken);int level=layout.lines.getOrDefault(offset,previous);
            if(!row.isEmpty())result.append(" ".repeat(level*width)).append(row);
            var matcher=FormulaEditorSymbols.LEXER.matcher(rows[i]);
            while(matcher.find()&&!matcher.group().startsWith("//"))previousToken=matcher.group();
            previous=level;if(i+1<rows.length)result.append('\n');offset+=rows[i].length()+1;
        }
        return result.toString();
    }
    private static String spacing(String row,Deque<Boolean> parentheses,String previousToken){
        var matcher=FormulaEditorSymbols.LEXER.matcher(row);
        var result=new StringBuilder();
        String previous="";
        int previousEnd=0;
        boolean previousPrefix=false;
        boolean afterCondition=false;
        while(matcher.find()){
            String token=matcher.group();
            boolean prefix=token.equals("!")||(token.equals("-")||token.equals("+"))
                &&(previous.isEmpty()||previousPrefix||OPERATORS.contains(previous)
                    ||Set.of("(","{",",",";","return").contains(previous));
            if(!previous.isEmpty()&&(afterCondition&&!Set.of(")",",",";").contains(token)
                ||space(previous,token,previousPrefix,prefix,previousEnd<matcher.start())))result.append(' ');
            result.append(token);
            afterCondition=false;
            if(token.equals("("))parentheses.push(Set.of("if","for","while","switch").contains(previousToken));
            else if(token.equals(")")&&!parentheses.isEmpty())afterCondition=parentheses.pop();
            previousToken=token;
            previous=token;
            previousEnd=matcher.end();
            previousPrefix=prefix;
        }
        return result.toString();
    }
    private static boolean space(String left,String right,boolean leftPrefix,boolean rightPrefix,boolean hadSpace){
        if(right.startsWith("//"))return true;
        if(left.equals(".")||right.equals("."))return hadSpace&&digitEdge(left,right);
        if(Set.of(")",",",";").contains(right)||left.equals("("))return false;
        if(left.equals("{")&&right.equals("}"))return false;
        if(leftPrefix)return hadSpace&&(right.charAt(0)==left.charAt(0)||right.equals("="));
        if(OPERATORS.contains(left)||!rightPrefix&&OPERATORS.contains(right))return true;
        if(right.equals("("))return CONTROL.contains(left)||Set.of(";",",","{","}").contains(left);
        if(right.equals("++")||right.equals("--"))return hadSpace&&(!word(left)||digitEdge(left,right));
        if(left.equals("++")||left.equals("--"))return hadSpace||Set.of("=","+","-").contains(right);
        if(left.equals(",")||left.equals(";")||left.equals("{")||right.equals("{")||right.equals("}")||left.equals("}"))return true;
        return hadSpace||word(left)&&word(right)&&!digitEdge(left,right)
            ||rightPrefix&&(left.equals(")")||left.equals("return"));
    }
    private static boolean word(String token){return Character.isJavaIdentifierPart(token.charAt(0));}
    private static boolean digitEdge(String left,String right){
        return Character.isDigit(left.charAt(left.length()-1))||Character.isDigit(right.charAt(0));
    }
    private void mark(int level){if(at<tokens.size()){int line=source.lastIndexOf('\n',Math.max(0,tokens.get(at).start()-1))+1;lines.putIfAbsent(line,level);}next=level;}
    private boolean peek(String value){return at<tokens.size()&&tokens.get(at).text().equals(value);}
    private void statement(int level,int depth){
        if(depth>128||at>=tokens.size()){next=level;pending=true;return;}mark(level);
        if(peek("{")){
            at++;while(at<tokens.size()&&!peek("}")){int before=at;statement(level+1,depth+1);if(before==at)at++;}
            if(at==tokens.size()){next=level+1;pending=true;return;}mark(level);at++;next=level;pending=false;return;
        }
        if(peek("if")||peek("for")||peek("while")){
            at++;int parentheses=0;
            while(at<tokens.size()){
                String t=tokens.get(at++).text();if(t.equals("("))parentheses++;else if(t.equals(")")&&--parentheses==0)break;
            }
            if(at==tokens.size()){next=level+1;pending=true;return;}
            statement(peek("{")?level:level+1,depth+1);
            if(peek("else")){mark(level);at++;if(at==tokens.size()){next=level+1;pending=true;return;}statement(peek("{")||peek("if")?level:level+1,depth+1);}
            if(at==tokens.size()&&pending)return;next=level;return;
        }
        int parentheses=0;
        while(at<tokens.size()){
            String t=tokens.get(at).text();
            if(t.equals("{")&&parentheses==0){statement(level,depth+1);return;}
            if(t.equals("}")&&parentheses==0)return;
            at++;if(t.equals("("))parentheses++;else if(t.equals(")"))parentheses--;
            else if(t.equals(";")&&parentheses==0){next=level;pending=false;return;}
        }
        next=parentheses>0?level+1:level;pending=true;
    }
}
