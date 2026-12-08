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
s0: db 118,97,108,111,114,32,100,101,32,65,32,101,32,73,109,112,97,114,58,32,0
s1: db 118,97,108,111,114,32,100,101,32,65,32,101,32,80,97,114,58,32,0
s2: db 65,32,101,32,73,103,117,97,108,32,97,32,66,32,0
s3: db 65,32,101,32,77,101,110,111,114,32,113,117,101,32,66,58,32,0

section .bss
v1_a: resq 1
v2_b: resq 1
v3_c: resq 1
v4_d: resq 1

section .text
main:
	push rbp
	mov rbp, rsp
	call f_exemplo
	xor eax, eax
	pop rbp
	ret

f_exemplo:
	push rbp
	mov rbp, rsp
	lea rsi, [v1_a]
	lea rdi, [fmt_int]
	xor eax, eax
	call scanf wrt ..plt
	lea rsi, [v2_b]
	lea rdi, [fmt_int]
	xor eax, eax
	call scanf wrt ..plt
	mov rax, [v1_a]
	push rax
	mov rax, [v2_b]
	mov rcx, rax
	pop rax
	cmp rax, rcx
	setl al
	movzx eax, al
	test rax, rax
	jz L0
L1:
	mov rax, [v1_a]
	push rax
	mov rax, [v2_b]
	mov rcx, rax
	pop rax
	cmp rax, rcx
	setl al
	movzx eax, al
	test rax, rax
	jz L2
	mov rax, [v1_a]
	push rax
	mov rax, 2
	mov rcx, rax
	pop rax
	cqo
	idiv rcx
	cvtsi2sd xmm0, rax
	movsd [v4_d], xmm0
	movsd xmm0, [v4_d]
	sub rsp, 8
	movsd [rsp], xmm0
	mov rax, [v1_a]
	cvtsi2sd xmm1, rax
	movsd xmm0, [rsp]
	add rsp, 8
	ucomisd xmm0, xmm1
	setne al
	movzx eax, al
	test rax, rax
	jz L3
	lea rsi, [s0]
	lea rdi, [fmt_str]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v1_a]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	lea rdi, [fmt_nl]
	xor eax, eax
	call printf wrt ..plt
	jmp L4
L3:
	lea rsi, [s1]
	lea rdi, [fmt_str]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v1_a]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	lea rdi, [fmt_nl]
	xor eax, eax
	call printf wrt ..plt
L4:
	mov rax, [v1_a]
	push rax
	mov rax, 1
	mov rcx, rax
	pop rax
	add rax, rcx
	mov [v1_a], rax
	jmp L1
L2:
	jmp L5
L0:
	mov rax, [v1_a]
	push rax
	mov rax, [v2_b]
	mov rcx, rax
	pop rax
	cmp rax, rcx
	sete al
	movzx eax, al
	test rax, rax
	jz L6
	lea rsi, [s2]
	lea rdi, [fmt_str]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v1_a]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v2_b]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	lea rdi, [fmt_nl]
	xor eax, eax
	call printf wrt ..plt
	jmp L7
L6:
	lea rsi, [s3]
	lea rdi, [fmt_str]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v1_a]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	mov rax, [v2_b]
	mov rsi, rax
	lea rdi, [fmt_int]
	xor eax, eax
	call printf wrt ..plt
	lea rdi, [fmt_nl]
	xor eax, eax
	call printf wrt ..plt
L7:
L5:
	leave
	ret
