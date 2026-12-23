import java.io.StringReader;
import java.util.stream.Stream;

import java_cup.runtime.Symbol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/** Verifica el scanner directamente y comprueba el contrato completo de Symbol. */
class LexerTest {
    private static Lexer scanner(String entrada) {
        return new Lexer(new StringReader(entrada));
    }

    private static void verificar(Lexer lexer, int tipo, String lexema,
                                  int linea, int columna) throws Exception {
        Symbol token = lexer.next_token();
        assertAll(
                () -> assertEquals(tipo, token.sym),
                () -> assertEquals(lexema, token.value),
                () -> assertEquals(linea, token.left),
                () -> assertEquals(columna, token.right)
        );
    }

    /** Consume hasta EOF y comprueba que exista un único error (posiciones desde uno). */
    private static void verificarError(Lexer lexer, String lexema, int linea, int columna) throws Exception {
        assertEquals(sym.EOF, lexer.next_token().sym);
        assertEquals(1, lexer.getErrores().size());
        Lexer.ErrorLexico error = lexer.getErrores().get(0);
        assertEquals(lexema, error.lexema());
        assertEquals(linea, error.linea());
        assertEquals(columna, error.columna());
    }

    @ParameterizedTest
    @ValueSource(strings = {"'a'", "'1'", "' '", "'ñ'", "'\\n'", "'\\''", "'\\\\'"})
    void reconoceCaracteres(String lexema) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, sym.CHAR_LITERAL, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"hola mundo\"", "\"a | ¡ b !\"", "\"di \\\"si\\\" \\n\""})
    void reconoceCadenas(String lexema) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, sym.STRING_LITERAL, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @Test
    void descartaComentarios() throws Exception {
        Lexer lexer = scanner("| int x\n¡ a\nb ! int");
        verificar(lexer, sym.INT, "int", 2, 4);
        assertEquals(sym.EOF, lexer.next_token().sym);
        assertTrue(lexer.getErrores().isEmpty());
    }

    @Test
    void descartaDesigualdadDentroDelComentario() throws Exception {
        String entrada = "¡ Comparación a != b ! int";
        Lexer lexer = scanner(entrada);
        verificar(lexer, sym.INT, "int", 0, entrada.indexOf("int"));
        assertEquals(sym.EOF, lexer.next_token().sym);
        assertTrue(lexer.getErrores().isEmpty());
    }

    @Test
    void distingueDesigualdadDentroYFueraDelComentario() throws Exception {
        Lexer lexer = scanner("!=¡!=\r\n!=! !=");
        verificar(lexer, sym.NOTEQUAL, "!=", 0, 0);
        verificar(lexer, sym.NOTEQUAL, "!=", 1, 4);
        assertEquals(sym.EOF, lexer.next_token().sym);
        assertTrue(lexer.getErrores().isEmpty());
    }

    @Test
    void registraComentarioSinCerrarConDesigualdad() throws Exception {
        Lexer lexer = scanner("  ¡ a != b\nint");
        verificarError(lexer, "¡", 1, 3);
        assertEquals("Comentario multilínea sin cerrar", lexer.getErrores().get(0).motivo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"#", "''", "'ab'", "025", "\"sin cerrar", "\"mal \\q\""})
    void continuaEnLaSiguienteLinea(String malo) throws Exception {
        Lexer lexer = scanner(malo + " int\r\nfloat");
        if (malo.equals("\"sin cerrar")) {
            lexer = scanner(malo + "\r\nfloat");
        }
        verificar(lexer, sym.FLOAT, "float", 1, 0);
        assertEquals(1, lexer.getErrores().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"¡ abierto\nint", "\"abierta"})
    void reportaSinCerrarAlFinal(String entrada) throws Exception {
        Lexer lexer = scanner(entrada);
        assertEquals(sym.EOF, lexer.next_token().sym);
        assertEquals(1, lexer.getErrores().size());
        assertEquals(1, lexer.getErrores().get(0).linea());
    }

    static Stream<Arguments> palabras() {
        return Stream.of(
                Arguments.of("glob", sym.GLOBAL), Arguments.of("loc", sym.LOCAL),
                Arguments.of("int", sym.INT), Arguments.of("float", sym.FLOAT),
                Arguments.of("bool", sym.BOOL), Arguments.of("char", sym.CHAR),
                Arguments.of("string", sym.STRING), Arguments.of("coal", sym.COAL),
                Arguments.of("if", sym.IF), Arguments.of("elif", sym.ELIF),
                Arguments.of("else", sym.ELSE), Arguments.of("loop", sym.LOOP),
                Arguments.of("switch", sym.SWITCH), Arguments.of("case", sym.CASE),
                Arguments.of("default", sym.DEFAULT), Arguments.of("return", sym.RETURN),
                Arguments.of("break", sym.BREAK), Arguments.of("exit", sym.EXIT),
                Arguments.of("when", sym.WHEN), Arguments.of("end", sym.END),
                Arguments.of("show", sym.SHOW), Arguments.of("get", sym.GET),
                Arguments.of("gift", sym.GIFT), Arguments.of("navidad", sym.NAVIDAD),
                Arguments.of("pot", sym.POTE), Arguments.of("mod", sym.MODU),
                Arguments.of("true", sym.BOOLEAN_LITERAL), Arguments.of("false", sym.BOOLEAN_LITERAL)
        );
    }

    @ParameterizedTest
    @MethodSource("palabras")
    void reconocePalabrasCompletas(String palabra, int tipo) throws Exception {
        String sufijo = palabra + "2";
        String prefijo = "_" + palabra;
        Lexer lexer = scanner(palabra + " " + sufijo + " " + prefijo);
        verificar(lexer, tipo, palabra, 0, 0);
        verificar(lexer, sym.IDENTIFIER, sufijo, 0, palabra.length() + 1);
        verificar(lexer, sym.IDENTIFIER, prefijo, 0, palabra.length() + sufijo.length() + 2);
        verificar(lexer, sym.EOF, "", 0, palabra.length() + sufijo.length() + prefijo.length() + 2);
    }

    static Stream<Arguments> simbolos() {
        return Stream.of(
                Arguments.of("¿", sym.BLOCKSTART), Arguments.of("?", sym.BLOCKEND),
                Arguments.of("ʃ", sym.STARTIN), Arguments.of("ʅ", sym.ENDIND),
                Arguments.of("є", sym.STARTPA), Arguments.of("э", sym.ENDPA),
                Arguments.of("»", sym.ENDEXP), Arguments.of(",", sym.COMMA),
                Arguments.of("\u0370", sym.ASSIGN),
                Arguments.of("+", sym.PLUS), Arguments.of("-", sym.REST),
                Arguments.of("/", sym.DIV), Arguments.of("//", sym.INTDIV),
                Arguments.of("*", sym.MULT), Arguments.of("++", sym.INCREMENT),
                Arguments.of("--", sym.DECREMENT), Arguments.of("<", sym.LESSTHAN),
                Arguments.of(">", sym.MORETHAN), Arguments.of("<=", sym.LESSEQUAL),
                Arguments.of(">=", sym.MOREEQUAL), Arguments.of("=", sym.EQUAL),
                Arguments.of("!=", sym.NOTEQUAL), Arguments.of("λ", sym.CON),
                Arguments.of("θ", sym.DIS), Arguments.of("Σ", sym.NOT)
        );
    }

    @ParameterizedTest
    @MethodSource("simbolos")
    void reconoceSimbolos(String lexema, int tipo) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, tipo, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"edad", "Edad", "_edad", "edad2", "edad_total", "_contador25", "_",
            "globalVariable", "integerValue", "trueValue", "potencia", "modulo", "INT", "False"})
    void reconoceIdentificadores(String lexema) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, sym.IDENTIFIER, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "25", "12345", "9999999999999999999999999999"})
    void reconoceEnteros(String lexema) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, sym.INTEGER_LITERAL, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.0", "5.0", "2.5", "0.005", "12.305", "5.01", "100.10001"})
    void reconoceFlotantes(String lexema) throws Exception {
        Lexer lexer = scanner(lexema);
        verificar(lexer, sym.FLOAT_LITERAL, lexema, 0, 0);
        verificar(lexer, sym.EOF, "", 0, lexema.length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"00", "025", "0012", "1e3", "2.50", "5.00", "0.00", "02.5",
            ".5", "5.", "2.5e3", "0xFF", "0b11", "1.2.3", "2edad", "5.010", "12.000",
            "3E2", "0XFF", "5._"})
    void rechazaCandidatoNumericoCompleto(String lexema) throws Exception {
        Lexer lexer = scanner(" \n  " + lexema);
        // La primera llamada debe fallar, sin retornar un prefijo válido.
        verificarError(lexer, lexema, 2, 3);
    }

    @Test
    void separaSignosDeLiteralesYOperadoresUnarios() throws Exception {
        Lexer lexer = scanner("5-3 5+3 -25 +25 -3.14 ++contador --contador");
        verificar(lexer, sym.INTEGER_LITERAL, "5", 0, 0);
        verificar(lexer, sym.REST, "-", 0, 1);
        verificar(lexer, sym.INTEGER_LITERAL, "3", 0, 2);
        verificar(lexer, sym.INTEGER_LITERAL, "5", 0, 4);
        verificar(lexer, sym.PLUS, "+", 0, 5);
        verificar(lexer, sym.INTEGER_LITERAL, "3", 0, 6);
        verificar(lexer, sym.REST, "-", 0, 8);
        verificar(lexer, sym.INTEGER_LITERAL, "25", 0, 9);
        verificar(lexer, sym.PLUS, "+", 0, 12);
        verificar(lexer, sym.INTEGER_LITERAL, "25", 0, 13);
        verificar(lexer, sym.REST, "-", 0, 16);
        verificar(lexer, sym.FLOAT_LITERAL, "3.14", 0, 17);
        verificar(lexer, sym.INCREMENT, "++", 0, 22);
        verificar(lexer, sym.IDENTIFIER, "contador", 0, 24);
        verificar(lexer, sym.DECREMENT, "--", 0, 33);
        verificar(lexer, sym.IDENTIFIER, "contador", 0, 35);
        verificar(lexer, sym.EOF, "", 0, 43);
    }

    @Test
    void conservaPosicionesYOrdenConUnicode() throws Exception {
        Lexer lexer = scanner("  glob\r\n\tint\r\n");
        verificar(lexer, sym.GLOBAL, "glob", 0, 2);
        verificar(lexer, sym.INT, "int", 1, 1);
        verificar(lexer, sym.EOF, "", 2, 0);

        lexer = scanner("ʃxʅ!=ʃ0.005ʅ\n  єtrueэλєfalseэ\r\n");
        verificar(lexer, sym.STARTIN, "ʃ", 0, 0);
        verificar(lexer, sym.IDENTIFIER, "x", 0, 1);
        verificar(lexer, sym.ENDIND, "ʅ", 0, 2);
        verificar(lexer, sym.NOTEQUAL, "!=", 0, 3);
        verificar(lexer, sym.STARTIN, "ʃ", 0, 5);
        verificar(lexer, sym.FLOAT_LITERAL, "0.005", 0, 6);
        verificar(lexer, sym.ENDIND, "ʅ", 0, 11);
        verificar(lexer, sym.STARTPA, "є", 1, 2);
        verificar(lexer, sym.BOOLEAN_LITERAL, "true", 1, 3);
        verificar(lexer, sym.ENDPA, "э", 1, 7);
        verificar(lexer, sym.CON, "λ", 1, 8);
        verificar(lexer, sym.STARTPA, "є", 1, 9);
        verificar(lexer, sym.BOOLEAN_LITERAL, "false", 1, 10);
        verificar(lexer, sym.ENDPA, "э", 1, 15);
        verificar(lexer, sym.EOF, "", 2, 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"α", "ѐ", ".", "#"})
    void detectaEntradaNoReconocida(String lexema) throws Exception {
        Lexer lexer = scanner("    glob\r\n\t" + lexema);
        verificar(lexer, sym.GLOBAL, "glob", 0, 4);
        verificarError(lexer, lexema, 2, 2);
    }

    @Test
    void separaSignoYDetectaNumeroInvalido() throws Exception {
        Lexer lexer = scanner("+025");
        verificar(lexer, sym.PLUS, "+", 0, 0);
        verificarError(lexer, "025", 1, 2);
    }

    @Test
    void separaDelimitadoresYPalabrasAdyacentes() throws Exception {
        Lexer lexer = scanner("¿xͰ-5»? exit when end loop");
        verificar(lexer, sym.BLOCKSTART, "¿", 0, 0);
        verificar(lexer, sym.IDENTIFIER, "x", 0, 1);
        verificar(lexer, sym.ASSIGN, "Ͱ", 0, 2);
        verificar(lexer, sym.REST, "-", 0, 3);
        verificar(lexer, sym.INTEGER_LITERAL, "5", 0, 4);
        verificar(lexer, sym.ENDEXP, "»", 0, 5);
        verificar(lexer, sym.BLOCKEND, "?", 0, 6);
        verificar(lexer, sym.EXIT, "exit", 0, 8);
        verificar(lexer, sym.WHEN, "when", 0, 13);
        verificar(lexer, sym.END, "end", 0, 18);
        verificar(lexer, sym.LOOP, "loop", 0, 22);
        verificar(lexer, sym.EOF, "", 0, 26);
    }

    @Test
    void aplicaCoincidenciaMasLarga() throws Exception {
        Lexer lexer = scanner("///+++---<=>===!=");
        verificar(lexer, sym.INTDIV, "//", 0, 0);
        verificar(lexer, sym.DIV, "/", 0, 2);
        verificar(lexer, sym.INCREMENT, "++", 0, 3);
        verificar(lexer, sym.PLUS, "+", 0, 5);
        verificar(lexer, sym.DECREMENT, "--", 0, 6);
        verificar(lexer, sym.REST, "-", 0, 8);
        verificar(lexer, sym.LESSEQUAL, "<=", 0, 9);
        verificar(lexer, sym.MOREEQUAL, ">=", 0, 11);
        verificar(lexer, sym.EQUAL, "=", 0, 13);
        verificar(lexer, sym.EQUAL, "=", 0, 14);
        verificar(lexer, sym.NOTEQUAL, "!=", 0, 15);
        verificar(lexer, sym.EOF, "", 0, 17);
    }

    @Test
    void eofYCatalogo() throws Exception {
        verificar(scanner(""), sym.EOF, "", 0, 0);
        verificar(scanner(" \n  "), sym.EOF, "", 1, 2);
        assertEquals(59, sym.terminalNames.length); // 57 ordinarios y dos propios de CUP.
        assertEquals("CHAR_LITERAL", sym.terminalNames[sym.CHAR_LITERAL]);
        assertEquals("STRING_LITERAL", sym.terminalNames[sym.STRING_LITERAL]);
    }

    @Test
    void separaIdentificadoresYOperadores() throws Exception {
        Lexer lexer = scanner("edad-total edad total");
        verificar(lexer, sym.IDENTIFIER, "edad", 0, 0);
        verificar(lexer, sym.REST, "-", 0, 4);
        verificar(lexer, sym.IDENTIFIER, "total", 0, 5);
        verificar(lexer, sym.IDENTIFIER, "edad", 0, 11);
        verificar(lexer, sym.IDENTIFIER, "total", 0, 16);
        verificar(lexer, sym.EOF, "", 0, 21);
    }
}
