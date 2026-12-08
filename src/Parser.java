import java.util.Queue;

public class Parser {
    private final Queue<Token> tokens;

    private final SymbolTable symbols = new SymbolTable();
    private final CodeTable codes = new CodeTable();
    private final CodeGen gen = new CodeGen();

    public Parser(Queue<Token> tokens) {
        this.tokens = tokens;
    }

    public SymbolTable getSymbolTable() {
    	return symbols;
    }
    public CodeTable getCodeTable() {
    	return codes;
    }
    public CodeGen getCodeGen() {
    	return gen;
    }

    private Token peek() {
        return tokens.element();
    }

    private Token consume(TokenType type) {
        Token token = tokens.poll();
        if (token.getType() == type) {
        	System.out.print(token.toString() +" ");
            return token;
        }
        System.out.println();
        throw new RuntimeException("Syntax Error: Expected " + type + " but found " + token.getType() + ". Line " + token.getLine());
    }

    public void parse() {
    	function();
        consume(TokenType.EOF);
    }

    private int[] block() {
    	int open = consume(TokenType.LBRACE).getLine();
    	program();
    	int close = consume(TokenType.RBRACE).getLine();
    	return new int[] {open, close};
    }

    // Function
    private void function() {
    	Token type = consume(TokenType.TYPE);
    	Token name = consume(TokenType.NAME);

    	symbols.enterScope();
    	SymbolTable.Entry functionSymbol = symbols.declare(name.getValue(), "Função(" + type.getValue() + ")", name.getLine());
    	CodeTable.Entry functionCode = codes.openFunction(name.getValue());
    	functionCode.start1 = type.getLine();
    	symbols.enterScope();
    	gen.beginFunction(name.getValue());

    	consume(TokenType.LPAREN);
    	if (peek().getType() == TokenType.TYPE) {
    		parameter();
    		while (peek().getType() == TokenType.COMMA) {
    			consume(TokenType.COMMA);
    			parameter();
    		}
    	}
    	consume(TokenType.RPAREN);
    	int[] body = block();
    	gen.endFunction();

    	functionCode.end1 = body[1];
    	functionCode.start2 = body[0];
    	functionCode.end2 = body[1];
    	functionSymbol.endLine = body[1];
    	symbols.exitScope();
    	symbols.exitScope();
    }

    private SymbolTable.Entry variable(Token type, Token name) {
    	SymbolTable.Entry entry = symbols.declare(name.getValue(), type.getValue(), name.getLine());
    	gen.reserve(entry.label);
    	return entry;
    }

    private void parameter() {
    	variable(consume(TokenType.TYPE), consume(TokenType.NAME));
    }

    // Program
    private void program() {
    	command();
    	while (peek().getType() == TokenType.SEMICOLON) {
    		consume(TokenType.SEMICOLON);
    		command();
    	}
    }
    private void command() {
    	switch (peek().getType()) {
    	case TokenType.IF:
    		if_command();
    		break;
    	case TokenType.WHILE:
    		while_command();
    		break;
    	case TokenType.FOR:
    		for_command();
    		break;
    	case TokenType.TYPE:
    		declaration();
    		break;
    	case TokenType.NAME:
    		SymbolTable.Entry target = use(compound_name());
    		switch (peek().getType()) {
    		case TokenType.ASSIGN:
    			if (target == null) {
    				throw new RuntimeException("\nSyntax Error: Invalid assignment target. Line " + peek().getLine());
    			}
    			assignment(target);
    			break;
    		case TokenType.SEMICOLON:
    			break;
			default:
				throw new RuntimeException("\nSyntax Error: Unexpected token " + peek().getType() +", expected ASSIGN. Line " + peek().getLine());
    		}
    		break;
    	case TokenType.SEMICOLON, TokenType.RBRACE:
    		break;
    	default:
    		throw new RuntimeException("\nSyntax Error: Unexpected token " + peek().getType() +", expected commands or rbrace. Line " + peek().getLine());
    	}
    }

    private void declaration() {
    	Token type = consume(TokenType.TYPE);
    	Token name = consume(TokenType.NAME);
    	SymbolTable.Entry entry = variable(type, name);
    	switch (peek().getType()) {
    	case TokenType.ASSIGN:
    		assignment(entry);
    		break;
    	case TokenType.SEMICOLON:
    		break;
    	default:
    		throw new RuntimeException("\nSyntax Error: Unexpected token " + peek().getType() +", expected ASSIGN. Line " + peek().getLine());
    	}
    }

    private SymbolTable.Entry use(Token variable) {
    	return variable == null ? null : symbols.use(variable.getValue(), variable.getLine());
    }


    // If
    private void if_command() {
    	consume(TokenType.IF);
    	CodeTable.Entry code = codes.open("IF");
    	consume(TokenType.LPAREN);
    	logic_expression();
    	consume(TokenType.RPAREN);
    	String otherwise = gen.newLabel();
    	gen.jumpIfFalse(otherwise);

    	symbols.enterScope();
    	int[] block1 = block();
    	symbols.exitScope();
    	code.start1 = block1[0];
    	code.end1 = block1[1];

    	if (peek().getType() == TokenType.ELSE) {
    		String end = gen.newLabel();
    		gen.jump(end);
    		gen.label(otherwise);
    		consume(TokenType.ELSE);
    		codes.markElse(code);
    		symbols.enterScope();
    		int[] block2 = block();
    		symbols.exitScope();
    		code.start2 = block2[0];
    		code.end2 = block2[1];
    		gen.label(end);
    	} else {
    		gen.label(otherwise);
    	}
    }

    // While
    private void while_command() {
    	consume(TokenType.WHILE);
    	CodeTable.Entry code = codes.open("WHILE");
    	String start = gen.newLabel();
    	String end = gen.newLabel();
    	gen.label(start);
    	consume(TokenType.LPAREN);
    	logic_expression();
    	consume(TokenType.RPAREN);
    	gen.jumpIfFalse(end);

    	symbols.enterScope();
    	int[] block1 = block();
    	symbols.exitScope();
    	code.start1 = block1[0];
    	code.end1 = block1[1];
    	gen.jump(start);
    	gen.label(end);
    }

    // For
    private void for_command() {
    	consume(TokenType.FOR);
    	CodeTable.Entry code = codes.open("FOR");
    	String condition = gen.newLabel();
    	String step = gen.newLabel();
    	String body = gen.newLabel();
    	String end = gen.newLabel();
    	consume(TokenType.LPAREN);

    	symbols.enterScope();
    	if (peek().getType() == TokenType.TYPE) {
    		declaration();
    	} else {
    		assignment_statement();
    	}
    	consume(TokenType.SEMICOLON);
    	gen.label(condition);
    	logic_expression();
    	gen.jumpIfFalse(end);
    	gen.jump(body);
    	consume(TokenType.SEMICOLON);
    	gen.label(step);
    	assignment_statement();
    	gen.jump(condition);

    	consume(TokenType.RPAREN);
    	gen.label(body);
    	int[] block1 = block();
    	symbols.exitScope();
    	code.start1 = block1[0];
    	code.end1 = block1[1];
    	gen.jump(step);
    	gen.label(end);
    }

    private void assignment_statement() {
    	SymbolTable.Entry target = use(compound_name());
    	if (target == null) {
    		throw new RuntimeException("\nSyntax Error: Invalid assignment target. Line " + peek().getLine());
    	}
    	assignment(target);
    }


    // Assignment
    private void assignment(SymbolTable.Entry target) {
    	int line = consume(TokenType.ASSIGN).getLine();
    	if (peek().getType() == TokenType.LITERAL) {
    		gen.store(target, gen.loadString(consume(TokenType.LITERAL).getValue()), line);
    	} else {
    		gen.store(target, math_expression(), line);
    	}
    }

    // Variables and calls
    private Token compound_name() {
    	Token first = consume(TokenType.NAME);
    	if (peek().getType() == TokenType.LPAREN) {
    		consume(TokenType.LPAREN);
    		switch (first.getValue()) {
    		case "leia":
    			leia();
    			break;
    		case "escreva":
    			escreva();
    			break;
    		default:
    			throw new RuntimeException("\nCodegen Error: Unsupported call to '" + first.getValue() + "'. Line " + first.getLine());
    		}
    		consume(TokenType.RPAREN);
    		return null;
    	}
    	if (peek().getType() == TokenType.POINT) {
    		throw new RuntimeException("\nCodegen Error: Member access is not supported. Line " + peek().getLine());
    	}
    	return first;
    }

    private void leia() {
    	read();
    	while (peek().getType() == TokenType.COMMA) {
    		consume(TokenType.COMMA);
    		read();
    	}
    }

    private void read() {
    	Token name = consume(TokenType.NAME);
    	gen.read(use(name), name.getLine());
    }

    private void escreva() {
    	if (peek().getType() != TokenType.RPAREN) {
    		print();
    		while (peek().getType() == TokenType.COMMA) {
    			consume(TokenType.COMMA);
    			print();
    		}
    	}
    	gen.printNewline();
    }

    private void print() {
    	if (peek().getType() == TokenType.LITERAL) {
    		gen.printText(consume(TokenType.LITERAL).getValue());
    	} else {
    		gen.printValue(math_expression());
    	}
    }


    // Logic expression
    private void logic_expression() {
    	boolean_term();
    	while (peek().getType() == TokenType.OR) {
    		consume(TokenType.OR);
    		gen.push(CodeGen.Kind.INT);
    		boolean_term();
    		gen.logic(TokenType.OR);
    	}
    }

    private void boolean_term() {
    	boolean_factor();
    	while (peek().getType() == TokenType.AND) {
    		consume(TokenType.AND);
    		gen.push(CodeGen.Kind.INT);
    		boolean_factor();
    		gen.logic(TokenType.AND);
    	}
    }

    private void boolean_factor() {
    	if (peek().getType() == TokenType.NOT) {
    		consume(TokenType.NOT);
    		boolean_factor();
    		gen.not();
    	} else {
    		comparison();
    	}
    }

    private void comparison() {
    	CodeGen.Kind left = math_expression();
    	switch (peek().getType()) {
    	case TokenType.GREATER, TokenType.LESSER, TokenType.GREATER_EQUAL, TokenType.LESSER_EQUAL,TokenType.EQUAL,TokenType.DIFFERENT:
    		TokenType op = consume(peek().getType()).getType();
    		gen.push(left);
    		gen.compare(op, left, math_expression());
    		break;
    	default:
    		gen.truth(left);
    		break;
    	}
    }


    // Math expression
    private CodeGen.Kind math_expression() {
        CodeGen.Kind left = term();
        while (peek().getType() == TokenType.PLUS || peek().getType() == TokenType.MINUS) {
            TokenType op = consume(peek().getType()).getType();
            gen.push(left);
            left = gen.arith(op, left, term());
        }
        return left;
    }
    private CodeGen.Kind term() {
        CodeGen.Kind left = factor();
        while (peek().getType() == TokenType.MULTIPLY || peek().getType() == TokenType.DIVIDE) {
            TokenType op = consume(peek().getType()).getType();
            gen.push(left);
            left = gen.arith(op, left, factor());
        }
        return left;
    }
    private CodeGen.Kind factor() {
        switch (peek().getType()) {
        case TokenType.NAME:
        	SymbolTable.Entry entry = use(compound_name());
        	if (entry == null) {
        		throw new RuntimeException("\nCodegen Error: Call used as a value. Line " + peek().getLine());
        	}
        	return gen.load(entry);
		case TokenType.NUMBER:
		    return gen.number(consume(TokenType.NUMBER).getValue());
		case TokenType.LPAREN:
			consume(TokenType.LPAREN);
            CodeGen.Kind kind = math_expression();
            consume(TokenType.RPAREN);
			return kind;
		default:
			throw new RuntimeException("\nSyntax Error: Unexpected token " + peek().getType() +", expected NUMBER, NAME or LPAREN. Line " + peek().getLine());
        }
    }
}
