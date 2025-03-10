import subprocess
import csv
import os

# Configuração dos parâmetros
EXECUTABLE = "./matrixproduct"
SRC = "matrixproduct.cpp"
COMPILER = "g++"
OPTIMIZATION = "-O2"
OUTPUT_FILE = "results.csv"

# Definir tamanhos das matrizes
sizes = list(range(600, 3001, 400))  # De 600x600 até 3000x3000
large_sizes = list(range(4096, 10241, 2048))  # De 4096x4096 até 10240x10240
block_sizes = [128, 256, 512, 1024]  # Tamanhos de bloco para block-mult

# Compilar o código C++
print("Compiling ...")
compilation = subprocess.run([COMPILER, OPTIMIZATION, SRC, "-o", EXECUTABLE, "-lpapi"], capture_output=True, text=True)
if compilation.returncode != 0:
    print("Compilation error!\n", compilation.stderr)
    exit(1)

print("Code compiled successfully!")

# Criar/Limpar CSV
with open(OUTPUT_FILE, "w", newline="") as f:
    writer = csv.writer(f)
    writer.writerow(["Size", "Version", "Time (s)", "L1 DCM", "L2 DCM"])

# Função para rodar o teste e recolher métricas
def run_test(op, size, block=None):
     # Escolher o nome do ficheiro conforme o tipo de operação
    if op == 1:
        OUTPUT_FILE = "results_mult.csv"
    elif op == 2:
        OUTPUT_FILE = "results_line_mult.csv"
    elif op == 3:
        OUTPUT_FILE = "results_block_mult.csv"
    else:
        print("Invalid operation!")
        return None
    cmd = [EXECUTABLE, str(op), str(size)]
    if block:
        cmd.append(str(block))
    
    print(f"Running {'Block' if block else 'Normal'} Multiplication for {size}x{size}...")
    result = subprocess.run(cmd, capture_output=True, text=True)

    if result.returncode != 0:
        print(f"Error while runninga {cmd}:\n", result.stderr)
        return None

    # Extrair tempo e métricas do output
    output_lines = result.stdout.strip().split("\n")
    time = float(output_lines[-3].split(":")[1].strip())
    l1_dcm = int(output_lines[-2].split(":")[1].strip())
    l2_dcm = int(output_lines[-1].split(":")[1].strip())

    return [size, "Block" if block else "Normal", time, l1_dcm, l2_dcm]

# Executar testes para matrizes de 600x600 a 3000x3000 (Normal e Line Multiplication)
for size in sizes:
    # Normal Multiplication (OnMult)
    result = run_test(1, size)
    if result:
        with open(OUTPUT_FILE, "a", newline="") as f:
            csv.writer(f).writerow(result)
    
    # Line Multiplication (OnMultLine)
    result = run_test(2, size)
    if result:
        with open(OUTPUT_FILE, "a", newline="") as f:
            csv.writer(f).writerow(result)

# Executar testes para matrizes de 4096x4096 a 10240x10240 nos três métodos
for size in large_sizes:
    # Multiplicação normal
    result = run_test(1, size)
    if result:
        with open(OUTPUT_FILE, "a", newline="") as f:
            csv.writer(f).writerow(result)
    
    # Multiplicação por blocos
    for block in block_sizes:
        result = run_test(3, size, block)
        if result:
            with open(OUTPUT_FILE, "a", newline="") as f:
                csv.writer(f).writerow(result)

print(f"Tests completed! Results saved in {OUTPUT_FILE}.")
