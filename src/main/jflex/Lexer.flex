import java_cup.runtime.Symbol;

%%

%public
%class Lexer
%unicode
%cup
%line
%column

%state COMENTARIO, CADENA, PANICO

%{
    /** Error léxico. Línea y columna comienzan en 1. */
    public record ErrorLexico(int linea, int columna, String lexema, String motivo) {}

    private final java.util.List<ErrorLexico> errores = new java.util.ArrayList<>();
    /* Cadena en construcción y posición (desde cero) donde inició la cadena o comentario. */
    private final StringBuilder cadena = new StringBuilder();
    private int inicioLinea;
    private int inicioColumna;

    /** @return copia inmutable de los errores encontrados hasta el momento. */
    public java.util.List<ErrorLexico> getErrores() {
        return java.util.List.copyOf(errores);
    }

    /**
     * Construye un token con el lexema reconocido.
     * @param tipo terminal definido en sym.
     * @return Symbol con left = línea y right = columna, ambas desde cero.
     */
    private Symbol token(int tipo) {
        return new Symbol(tipo, yyline, yycolumn, yytext());
    }

    /* Guarda la posición inicial de un lexema que abarca varias reglas. */
    private void marcarInicio() {
        inicioLinea = yyline;
        inicioColumna = yycolumn;
    }

    /* Registra un error sin detener el análisis. Recibe posiciones desde cero. */
    private void registrar(int linea, int columna, String lexema, String motivo) {
        errores.add(new ErrorLexico(linea + 1, columna + 1, lexema, motivo));
    }

    /* Modo pánico: registra el error y descarta el resto de la línea. */
    private void panico(String motivo) {
        registrar(yyline, yycolumn, yytext(), motivo);
        yybegin(PANICO);
    }
%}

%eofval{
    if (yystate() == COMENTARIO) {
        registrar(inicioLinea, inicioColumna, "¡", "Comentario multilínea sin cerrar");
    } else if (yystate() == CADENA) {
        registrar(inicioLinea, inicioColumna, cadena.toString(), "Cadena sin cerrar");
    }
    yybegin(YYINITIAL);
    return new Symbol(sym.EOF, yyline, yycolumn, "");
%eofval}

/* Identificadores ASCII, sensibles a mayúsculas. */

Identificador = [a-zA-Z_] [a-zA-Z0-9_]*

/* Los signos positivos y negativos se reconocen como tokens independientes.
   Los enteros no admiten ceros iniciales, excepto el propio cero.
   Los flotantes requieren parte entera y decimal, y no admiten
   ceros decimales finales, excepto cuando la parte decimal es 0. */
Entero = 0|[1-9][0-9]*
Flotante = ([0]|[1-9][0-9]*)[.]([0]|[0-9]*[1-9])

/* Candidato numérico amplio: evita aceptar por partes 025, 2.50, 5.,
   .5, 1e3, 0xA y otras formas numéricas con letras o puntos adyacentes.
   En igualdad de longitud ganan las reglas válidas, situadas antes.*/
ParteNumerica = [0-9a-zA-Z_]
CandidatoNumerico = ([0-9]{ParteNumerica}*|"."[0-9]{ParteNumerica}*)("."{ParteNumerica}*)*

/* Caracteres de separación que no generan tokens. */
Espacio = [ \t\f\r\n]+

/* Escapes admitidos en char y string: \n \t \\ \' \" */
Escape = \\ [nt\\\'\"]
Caracter = \' ([^\'\\\r\n] | {Escape}) \'

%%

<YYINITIAL> {

/* Palabras reservadas.
   JFlex selecciona la coincidencia más larga y, en caso
   de empate, la primera regla declarada. */
"glob"       { return token(sym.GLOBAL); }
"loc"        { return token(sym.LOCAL); }
"int"        { return token(sym.INT); }
"float"      { return token(sym.FLOAT); }
"bool"       { return token(sym.BOOL); }
"char"       { return token(sym.CHAR); }
"string"     { return token(sym.STRING); }
"coal"       { return token(sym.COAL); }

"if"         { return token(sym.IF); }
"elif"       { return token(sym.ELIF); }
"else"       { return token(sym.ELSE); }
"loop"       { return token(sym.LOOP); }
"switch"     { return token(sym.SWITCH); }
"case"       { return token(sym.CASE); }
"default"    { return token(sym.DEFAULT); }
"return"     { return token(sym.RETURN); }
"break"      { return token(sym.BREAK); }
"exit"       { return token(sym.EXIT); }
"when"       { return token(sym.WHEN); }
"end"        { return token(sym.END); }

"show"       { return token(sym.SHOW); }
"get"        { return token(sym.GET); }
"gift"       { return token(sym.GIFT); }
"navidad"    { return token(sym.NAVIDAD); }

/* Delimitadores y asignación: se usan los caracteres Unicode del enunciado. */
"¿"          { return token(sym.BLOCKSTART); }
"?"          { return token(sym.BLOCKEND); }
"ʃ"          { return token(sym.STARTIN); }
"ʅ"          { return token(sym.ENDIND); }
"є"          { return token(sym.STARTPA); }
"э"          { return token(sym.ENDPA); }
"»"          { return token(sym.ENDEXP); }
","          { return token(sym.COMMA); }
"Ͱ"          { return token(sym.ASSIGN); }

/* Operadores aritméticos, relacionales y lógicos. */
"++"         { return token(sym.INCREMENT); }
"--"         { return token(sym.DECREMENT); }
"//"         { return token(sym.INTDIV); }
"+"          { return token(sym.PLUS); }
"-"          { return token(sym.REST); }
"/"          { return token(sym.DIV); }
"*"          { return token(sym.MULT); }
"pot"        { return token(sym.POTE); }
"mod"        { return token(sym.MODU); }

"<="         { return token(sym.LESSEQUAL); }
">="         { return token(sym.MOREEQUAL); }
"!="         { return token(sym.NOTEQUAL); }
"<"          { return token(sym.LESSTHAN); }
">"          { return token(sym.MORETHAN); }
"="          { return token(sym.EQUAL); }

"λ"          { return token(sym.CON); }
"θ"          { return token(sym.DIS); }
"Σ"          { return token(sym.NOT); }

/* Literales e identificadores. */
"true"|"false"  { return token(sym.BOOLEAN_LITERAL); }
{Flotante}     { return token(sym.FLOAT_LITERAL); }
{Entero}       { return token(sym.INTEGER_LITERAL); }
{Identificador} { return token(sym.IDENTIFIER); }

{Caracter}          { return token(sym.CHAR_LITERAL); }
"'"                 { panico("Literal de carácter mal formado"); }
\"                  { marcarInicio(); cadena.setLength(0); cadena.append(yytext()); yybegin(CADENA); }

/* Comentarios: se reconocen y se descartan. */
"|" [^\r\n]*        { }
"¡"                 { marcarInicio(); yybegin(COMENTARIO); }

{CandidatoNumerico} { panico("Literal numérico inválido"); }
{Espacio}           { }
[^]                 { panico("Entrada no reconocida"); }
}

<COMENTARIO> {
"!"                 { yybegin(YYINITIAL); }
[^!]+               { }
}

<CADENA> {
\"                  { cadena.append(yytext()); yybegin(YYINITIAL);
                      return new Symbol(sym.STRING_LITERAL, inicioLinea, inicioColumna, cadena.toString()); }
[^\"\\\r\n]+        { cadena.append(yytext()); }
{Escape}            { cadena.append(yytext()); }
\\ [^\r\n]          { panico("Secuencia de escape inválida"); }
\\                  { panico("Secuencia de escape incompleta"); }
/* El salto ya se consumió: el análisis sigue en la línea siguiente. */
\r\n|\r|\n          { registrar(inicioLinea, inicioColumna, cadena.toString(), "Cadena sin cerrar");
                      yybegin(YYINITIAL); }
}

<PANICO> {
\r\n|\r|\n          { yybegin(YYINITIAL); }
[^\r\n]+            { }
}
