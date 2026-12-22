import java_cup.runtime.Symbol;

%%

%public
%class Lexer
%unicode
%cup
%line
%column

%{
    /** Crea un token para la coincidencia actual y conserva su lexema exacto.
     * left = línea inicial, right = columna inicial (ambas desde cero).
     */
    private Symbol token(int tipo) {
        return new Symbol(tipo, yyline, yycolumn, yytext());
    }

/**
 * Construye un token a partir del lexema reconocido por el scanner.
 * Las posiciones de línea y columna comienzan desde cero.
 *
 * @param tipo Identificador del terminal definido en sym.
 * @return Symbol con el tipo, línea, columna y lexema original.
 */
    private IllegalArgumentException errorProvisional(String motivo) {
        return new IllegalArgumentException(motivo + ": " + yytext()
                + " (línea " + yyline + ", columna " + yycolumn + ")");
    }
%}

%eofval{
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

%%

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

/* Provisional: conserva esta detección de candidatos al integrar el registro de
   errores y el modo pánico. La acción actual termina el escaneo mediante excepción.*/
    /* TODO: Confirmar si los operadores escritos como palabrasrequieren separación respecto a los operandos. */
{CandidatoNumerico} { throw errorProvisional("Literal numérico inválido"); }
{Espacio} { /* Consumir sin retornar un token. */ }

/* Provisional: caracteres y cadenas, comentarios y recuperación se integrarán
   mediante sus propias reglas; este caso final detecta cualquier carácter restante. */
[^]                 { throw errorProvisional("Entrada no reconocida"); }
