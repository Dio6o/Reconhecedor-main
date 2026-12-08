import java.nio.charset.StandardCharsets;

public class CodeGen {

	public enum Kind { INT, FLOAT, STRING }

	private final StringBuilder text = new StringBuilder();
	private final StringBuilder data = new StringBuilder();
	private final StringBuilder bss = new StringBuilder();
	private int labels = 0;
	private int strings = 0;
	private int constants = 0;
	private String function = "";

	public static Kind kindOf(String type) {
		return switch (type) {
			case "float" -> Kind.FLOAT;
			case "string", "char" -> Kind.STRING;
			default -> Kind.INT;
		};
	}

	private void emit(String instruction) {
		text.append('\t').append(instruction).append('\n');
	}

	private void call(String target, String format, boolean real) {
		emit("lea rdi, [" + format + "]");
		emit(real ? "mov eax, 1" : "xor eax, eax");
		emit("call " + target + " wrt ..plt");
	}

	private String string(String literal) {
		String label = "s" + strings++;
		StringBuilder bytes = new StringBuilder();
		for (byte b : literal.substring(1, literal.length() - 1).getBytes(StandardCharsets.UTF_8)) {
			bytes.append(b & 0xFF).append(',');
		}
		data.append(label).append(": db ").append(bytes).append("0\n");
		return label;
	}

	private boolean operands(Kind left, Kind right) {
		if (left == Kind.STRING || right == Kind.STRING) {
			throw new RuntimeException("Semantic Error: operator can't be applied to string");
		}
		if (left == Kind.INT && right == Kind.INT) {
			emit("mov rcx, rax");
			emit("pop rax");
			return false;
		}
		emit(right == Kind.INT ? "cvtsi2sd xmm1, rax" : "movapd xmm1, xmm0");
		if (left == Kind.INT) {
			emit("pop rax");
			emit("cvtsi2sd xmm0, rax");
		} else {
			emit("movsd xmm0, [rsp]");
			emit("add rsp, 8");
		}
		return true;
	}

	public String newLabel() {
		return "L" + labels++;
	}

	public void label(String name) {
		text.append(name).append(":\n");
	}

	public void jump(String target) {
		emit("jmp " + target);
	}

	public void jumpIfFalse(String target) {
		emit("test rax, rax");
		emit("jz " + target);
	}

	public void reserve(String label) {
		bss.append(label).append(": resq 1\n");
	}

	public void beginFunction(String name) {
		function = name;
		label("f_" + name);
		emit("push rbp");
		emit("mov rbp, rsp");
	}

	public void endFunction() {
		emit("leave");
		emit("ret");
	}

	public void push(Kind kind) {
		if (kind == Kind.FLOAT) {
			emit("sub rsp, 8");
			emit("movsd [rsp], xmm0");
		} else {
			emit("push rax");
		}
	}

	public Kind number(String value) {
		if (value.contains(".")) {
			String label = "c" + constants++;
			data.append(label).append(": dq ").append(value).append('\n');
			emit("movsd xmm0, [" + label + "]");
			return Kind.FLOAT;
		}
		emit("mov rax, " + value);
		return Kind.INT;
	}

	public Kind load(SymbolTable.Entry entry) {
		Kind kind = kindOf(entry.type);
		emit(kind == Kind.FLOAT ? "movsd xmm0, [" + entry.label + "]" : "mov rax, [" + entry.label + "]");
		return kind;
	}

	public Kind loadString(String literal) {
		emit("lea rax, [" + string(literal) + "]");
		return Kind.STRING;
	}

	public void store(SymbolTable.Entry target, Kind value, int line) {
		Kind kind = kindOf(target.type);
		if ((kind == Kind.STRING) != (value == Kind.STRING)) {
			throw new RuntimeException("Semantic Error: incompatible types in assignment to '" + target.name + "'. Line " + line);
		}
		if (kind == Kind.FLOAT && value == Kind.INT) emit("cvtsi2sd xmm0, rax");
		if (kind == Kind.INT && value == Kind.FLOAT) emit("cvttsd2si rax, xmm0");
		emit(kind == Kind.FLOAT ? "movsd [" + target.label + "], xmm0" : "mov [" + target.label + "], rax");
	}

	public Kind arith(TokenType op, Kind left, Kind right) {
		boolean real = operands(left, right);
		if (real) {
			switch (op) {
				case PLUS -> emit("addsd xmm0, xmm1");
				case MINUS -> emit("subsd xmm0, xmm1");
				case MULTIPLY -> emit("mulsd xmm0, xmm1");
				default -> emit("divsd xmm0, xmm1");
			}
			return Kind.FLOAT;
		}
		switch (op) {
			case PLUS -> emit("add rax, rcx");
			case MINUS -> emit("sub rax, rcx");
			case MULTIPLY -> emit("imul rax, rcx");
			default -> {
				emit("cqo");
				emit("idiv rcx");
			}
		}
		return Kind.INT;
	}

	public void compare(TokenType op, Kind left, Kind right) {
		boolean real = operands(left, right);
		emit(real ? "ucomisd xmm0, xmm1" : "cmp rax, rcx");
		String cc = switch (op) {
			case GREATER -> real ? "a" : "g";
			case LESSER -> real ? "b" : "l";
			case GREATER_EQUAL -> real ? "ae" : "ge";
			case LESSER_EQUAL -> real ? "be" : "le";
			case EQUAL -> "e";
			default -> "ne";
		};
		emit("set" + cc + " al");
		emit("movzx eax, al");
	}

	public void truth(Kind kind) {
		if (kind == Kind.FLOAT) {
			emit("xorpd xmm1, xmm1");
			emit("ucomisd xmm0, xmm1");
		} else {
			emit("test rax, rax");
		}
		emit("setne al");
		emit("movzx eax, al");
	}

	public void logic(TokenType op) {
		emit("pop rcx");
		emit(op == TokenType.AND ? "and rax, rcx" : "or rax, rcx");
	}

	public void not() {
		emit("xor rax, 1");
	}

	public void printValue(Kind kind) {
		if (kind == Kind.FLOAT) {
			call("printf", "fmt_real", true);
			return;
		}
		emit("mov rsi, rax");
		call("printf", kind == Kind.STRING ? "fmt_str" : "fmt_int", false);
	}

	public void printText(String literal) {
		emit("lea rsi, [" + string(literal) + "]");
		call("printf", "fmt_str", false);
	}

	public void printNewline() {
		call("printf", "fmt_nl", false);
	}

	public void read(SymbolTable.Entry target, int line) {
		Kind kind = kindOf(target.type);
		if (kind == Kind.STRING) {
			throw new RuntimeException("Semantic Error: leia can't read '" + target.name + "' of type " + target.type + ". Line " + line);
		}
		emit("lea rsi, [" + target.label + "]");
		call("scanf", kind == Kind.FLOAT ? "fmt_read_real" : "fmt_int", false);
	}

	@Override
	public String toString() {
		return """
default rel
extern printf
extern scanf
global main

section .data
fmt_int: db "%ld", 0
fmt_real: db "%g", 0
fmt_str: db "%s", 0
fmt_nl: db 10, 0
fmt_read_real: db "%lf", 0
""" + data + """

section .bss
""" + bss + """

section .text
main:
	push rbp
	mov rbp, rsp
	call f_%s
	xor eax, eax
	pop rbp
	ret

""".formatted(function) + text;
	}
}
