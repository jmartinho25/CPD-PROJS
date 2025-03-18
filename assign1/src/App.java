import java.util.Scanner;

public class App {
    public static void main(String[] args) {
        // Check if command-line arguments are provided
        if (args.length >= 2) {
            int op = Integer.parseInt(args[0]);
            int size = Integer.parseInt(args[1]);
            int blockSize = 0;

            if (op == 3 && args.length >= 3) {
                blockSize = Integer.parseInt(args[2]);
            }

            runTest(op, size, blockSize);
        } else {
            runInteractive();
        }
    }

    private static void runTest(int op, int size, int blockSize) {
        switch (op) {
            case 1:
                onMult(size, size);
                break;
            case 2:
                onMultLine(size, size);
                break;
            case 3:
                onMultBlock(size, size, blockSize);
                break;
            default:
                System.out.println("Invalid operation type");
        }
    }

    private static void runInteractive() {
        Scanner scanner = new Scanner(System.in);
        int op = 1;
        
        do {
            System.out.println("\n1. Multiplication");
            System.out.println("2. Line Multiplication");
            System.out.println("3. Block Multiplication");
            System.out.print("Selection?: ");
            op = scanner.nextInt();
            
            if (op == 0) {
                break;
            }
            
            System.out.print("Dimensions: lins=cols ? ");
            int lin = scanner.nextInt();
            int col = lin;
            
            switch (op) {
                case 1:
                    onMult(lin, col);
                    break;
                case 2:
                    onMultLine(lin, col);
                    break;
                case 3:
                    System.out.print("Block Size? ");
                    int blockSize = scanner.nextInt();
                    onMultBlock(lin, col, blockSize);
                    break;
            }
        } while (op != 0);
        
        scanner.close();
    }
    
    static void onMult(int m_ar, int m_br) {
        long startTime, endTime;
        double temp;
        int i, j, k;
        
        double[] pha = new double[m_ar * m_ar];
        double[] phb = new double[m_ar * m_ar];
        double[] phc = new double[m_ar * m_ar];
        
        // Initialize
        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_ar; j++) {
                pha[i * m_ar + j] = 1.0;
            }
        }
        
        for (i = 0; i < m_br; i++) {
            for (j = 0; j < m_br; j++) {
                phb[i * m_br + j] = (double)(i + 1);
            }
        }
        
        startTime = System.currentTimeMillis();
        
        // Matrix multiplication
        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_br; j++) {
                temp = 0;
                for (k = 0; k < m_ar; k++) {
                    temp += pha[i * m_ar + k] * phb[k * m_br + j];
                }
                phc[i * m_ar + j] = temp;
            }
        }
        
        endTime = System.currentTimeMillis();
        System.out.printf("Time: %.3f seconds\n", (endTime - startTime) / 1000.0);
        
        // Display 10 elements of the result matrix to verify correctness
        System.out.println("Result matrix: ");
        for (i = 0; i < 1; i++) {
            for (j = 0; j < Math.min(10, m_br); j++) {
                System.out.printf(phc[j] + " ");
            }
        }
        System.out.println();
    }
    
    // Line x line matrix multiplication
    static void onMultLine(int m_ar, int m_br) {
        long startTime, endTime;
        int i, j, k;

        double[] pha = new double[m_ar * m_ar];
        double[] phb = new double[m_ar * m_ar];
        double[] phc = new double[m_ar * m_ar];

        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_ar; j++) {
                pha[i * m_ar + j] = 1.0;
            }
        }

        for (i = 0; i < m_br; i++) {
            for (j = 0; j < m_br; j++) {
                phb[i * m_br + j] = (double) (i + 1);
            }
        }

        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_br; j++) {
                phc[i * m_ar + j] = 0.0;
            }
        }

        startTime = System.currentTimeMillis();

        for (i = 0; i < m_ar; i++) {
            for (k = 0; k < m_br; k++) {
                for (j = 0; j < m_ar; j++) {
                    phc[i * m_ar + j] += pha[i * m_ar + k] * phb[k * m_br + j];
                }
            }
        }

        endTime = System.currentTimeMillis();
        System.out.printf("Time: %.3f seconds\n", (endTime - startTime) / 1000.0);

        // Display 10 elements of the result matrix to verify correctness
        System.out.println("Result matrix: ");
        for (i = 0; i < 1; i++) {
            for (j = 0; j < Math.min(10, m_br); j++) {
                System.out.print(phc[j] + " ");
            }
        }
        System.out.println();
    }
    
    // Block x block matrix multiplication
    static void onMultBlock(int m_ar, int m_br, int bkSize) {
        long startTime, endTime;
        int i, j, k;
        int ii, jj, kk;

        double[] pha = new double[m_ar * m_ar];
        double[] phb = new double[m_ar * m_ar];
        double[] phc = new double[m_ar * m_ar];

        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_ar; j++) {
                pha[i * m_ar + j] = 1.0;
            }
        }

        for (i = 0; i < m_br; i++) {
            for (j = 0; j < m_br; j++) {
                phb[i * m_br + j] = (double) (i + 1);
            }
        }

        for (i = 0; i < m_ar; i++) {
            for (j = 0; j < m_br; j++) {
                phc[i * m_ar + j] = 0.0;
            }
        }

        startTime = System.currentTimeMillis();

        // Block multiplication
        for (ii = 0; ii < m_ar; ii += bkSize) {
            for (kk = 0; kk < m_br; kk += bkSize) {
                for (jj = 0; jj < m_ar; jj += bkSize) {

                    // Multiply block
                    for (i = ii; i < Math.min(ii + bkSize, m_ar); i++) {
                        for (k = kk; k < Math.min(kk + bkSize, m_ar); k++) {
                            for (j = jj; j < Math.min(jj + bkSize, m_br); j++) {
                            
                                phc[i * m_ar + j] += pha[i * m_ar + k] * phb[k * m_br + j];
                            }
                        }
                    }
                }
            }
        }

        endTime = System.currentTimeMillis();
        System.out.printf("Time: %.3f seconds\n", (endTime - startTime) / 1000.0);

        // Display 10 elements of the result matrix to verify correctness
        System.out.println("Result matrix: ");
        for (i = 0; i < 1; i++) {
            for (j = 0; j < Math.min(10, m_br); j++) {
                System.out.print(phc[j] + " ");
            }
        }
        System.out.println();
    }
}