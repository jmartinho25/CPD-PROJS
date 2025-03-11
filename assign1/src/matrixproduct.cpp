#include <stdio.h>
#include <iostream>
#include <iomanip>
#include <time.h>
#include <cstdlib>
#include <papi.h>
#include <string>
#include <filesystem>
#include <system_error>
#include <fstream>
#include <sstream>
#include <omp.h>


using namespace std;

#define SYSTEMTIME clock_t

string generateFilename(const string &outputDir, const string &opType) {
    string filename = outputDir + "/" + opType + ".txt";
    return filename;
}

bool writeToFile(const string &filename, const string &content, bool append = false) {
    try {
        ofstream file;
        if (append) {
            file.open(filename, ios::app);
        } else {
            file.open(filename, ios::out);
        }

        if (!file.is_open()) {
            cerr << "Failed to open file '" << filename << "'" << endl;
            return false;
        }

        file << content;

        if (file.fail()) {
            cerr << "Error writing to file '" << filename << "'" << endl;
            file.close();
            return false;
        }

        file.close();
        return true;
    } catch (const exception &e) {
        cerr << "Exception while writing to file: " << e.what() << endl;
        return false;
    }
}

bool createFolder(const string &folderName) {
    try {
        filesystem::path dir(folderName);

        if (filesystem::exists(dir)) {
            cout << "Folder '" << folderName << "' already exists." << endl;
            return true;
        }

        if (filesystem::create_directory(dir)) {
            cout << "Folder '" << folderName << "' created successfully." << endl;
            return true;
        } else {
            cout << "Failed to create folder '" << folderName << "'." << endl;
            return false;
        }
    } catch (const filesystem::filesystem_error &e) {
        cerr << "Error creating folder: " << e.what() << endl;
        return false;
    }
}

string OnMult(int m_ar, int m_br) {
    stringstream output;
    SYSTEMTIME Time1, Time2;

    char st[100];
    double temp;
    int i, j, k;

    double *pha, *phb, *phc;

    pha = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phb = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phc = (double *) malloc((m_ar * m_ar) * sizeof(double));

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            pha[i * m_ar + j] = (double) 1.0;

    for (i = 0; i < m_br; i++)
        for (j = 0; j < m_br; j++)
            phb[i * m_br + j] = (double) (i + 1);

    Time1 = clock();

    for (i = 0; i < m_ar; i++) {
        for (j = 0; j < m_br; j++) {
            temp = 0;
            for (k = 0; k < m_ar; k++) {
                temp += pha[i * m_ar + k] * phb[k * m_br + j];
            }
            phc[i * m_ar + j] = temp;
        }
    }

    Time2 = clock();
    sprintf(st, "Time: %3.3f seconds\n", (double) (Time2 - Time1) / CLOCKS_PER_SEC);
    cout << st;
    output << st;

    cout << "Result matrix: " << endl;
    output << "Result matrix: " << endl;
    for (i = 0; i < 1; i++) {
        for (j = 0; j < min(10, m_br); j++) {
            cout << phc[j] << " ";
            output << phc[j] << " ";
        }
    }
    cout << endl;
    output << endl;

    free(pha);
    free(phb);
    free(phc);

    return output.str();
}

string OnMultLine(int m_ar, int m_br) {
    stringstream output;
    SYSTEMTIME Time1, Time2;

    char st[100];
    double temp;
    int i, j, k;

    double *pha, *phb, *phc;

    pha = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phb = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phc = (double *) malloc((m_ar * m_ar) * sizeof(double));

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            pha[i * m_ar + j] = (double) 1.0;

    for (i = 0; i < m_br; i++)
        for (j = 0; j < m_br; j++)
            phb[i * m_br + j] = (double) (i + 1);

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            phc[i * m_ar + j] = (double) 0.0;

    Time1 = clock();

    for (i = 0; i < m_ar; i++) {
        for (k = 0; k < m_br; k++) {
            for (j = 0; j < m_ar; j++) {
                phc[i * m_ar + j] += pha[i * m_ar + k] * phb[k * m_br + j];
            }
        }
    }

    Time2 = clock();
    sprintf(st, "Time: %3.3f seconds\n", (double) (Time2 - Time1) / CLOCKS_PER_SEC);
    cout << st;
    output << st;

    // display 10 elements of the result matrix to verify correctness
    cout << "Result matrix: " << endl;
    output << "Result matrix: " << endl;

    for (i = 0; i < 1; i++) {
        for (j = 0; j < min(10, m_br); j++) {
            cout << phc[j] << " ";
            output << phc[j] << " ";
        }
    }
    cout << endl;
    output << endl;

    free(pha);
    free(phb);
    free(phc);

    return output.str();
}

string OnMultBlock(int m_ar, int m_br, int bkSize) {
    stringstream output;
    SYSTEMTIME Time1, Time2;

    char st[100];
    double temp;
    int ii, jj, kk, i, j, k;

    double *pha, *phb, *phc;

    pha = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phb = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phc = (double *) malloc((m_ar * m_ar) * sizeof(double));

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            pha[i * m_ar + j] = (double) 1.0;

    for (i = 0; i < m_br; i++)
        for (j = 0; j < m_br; j++)
            phb[i * m_br + j] = (double) (i + 1);

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            phc[i * m_ar + j] = (double) 0.0;

    Time1 = clock();

    // Block multiplication
    for (ii = 0; ii < m_ar; ii += bkSize)
        for (kk = 0; kk < m_ar; kk += bkSize)
            for (jj = 0; jj < m_br; jj += bkSize)
                // Multiply block
                for (i = ii; i < min(ii + bkSize, m_ar); i++)
                    for (k = kk; k < min(kk + bkSize, m_ar); k++)
                        for (j = jj; j < min(jj + bkSize, m_br); j++)
                            phc[i * m_ar + j] += pha[i * m_ar + k] * phb[k * m_br + j];

    Time2 = clock();
    sprintf(st, "Time: %3.3f seconds\n", (double) (Time2 - Time1) / CLOCKS_PER_SEC);
    cout << st;
    output << st;

    // display 10 elements of the result matrix to verify correctness
    cout << "Result matrix: " << endl;
    output << "Result matrix: " << endl;

    for (i = 0; i < 1; i++) {
        for (j = 0; j < min(10, m_br); j++) {
            cout << phc[j] << " ";
            output << phc[j] << " ";
        }
    }
    cout << endl;
    output << endl;

    free(pha);
    free(phb);
    free(phc);

    return output.str();
}

string OnMultLineParallel1(int m_ar, int m_br){
    stringstream output;
    
    double Time1, Time2;

    char st[100];
    double temp;
    int i, j, k;

    double *pha, *phb, *phc;

    pha = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phb = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phc = (double *) malloc((m_ar * m_ar) * sizeof(double));

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            pha[i * m_ar + j] = (double) 1.0;

    for (i = 0; i < m_br; i++)
        for (j = 0; j < m_br; j++)
            phb[i * m_br + j] = (double) (i + 1);

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            phc[i * m_ar + j] = (double) 0.0;

    Time1 = omp_get_wtime();

    #pragma omp parallel for
    for (int i = 0; i < m_ar; i++) {
        for (int k = 0; k < m_ar; k++) {
            for (int j = 0; j < m_br; j++) {
                phc[i * m_ar + j] += pha[i * m_ar + k] * phb[k * m_br + j];
            }
        }
    }

    Time2 = omp_get_wtime();
    sprintf(st, "Time: %3.3f seconds\n", Time2 - Time1);

    cout<< st;
    output << st;

    cout << "Result matrix: " << endl;
    output << "Result matrix: " << endl;

    for (i = 0; i < 1; i++) {
        for (j = 0; j < min(10, m_br); j++) {
            cout << phc[j] << " ";
            output << phc[j] << " ";
        }
    }
    cout << endl;
    output << endl;

    free(pha);
    free(phb);
    free(phc);

    return output.str();
}

string OnMultLineParallel2(int m_ar, int m_br){
    stringstream output;
    double Time1, Time2;

    char st[100];
    double temp;
    int i, j, k;

    double *pha, *phb, *phc;

    pha = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phb = (double *) malloc((m_ar * m_ar) * sizeof(double));
    phc = (double *) malloc((m_ar * m_ar) * sizeof(double));

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            pha[i * m_ar + j] = (double) 1.0;

    for (i = 0; i < m_br; i++)
        for (j = 0; j < m_br; j++)
            phb[i * m_br + j] = (double) (i + 1);

    for (i = 0; i < m_ar; i++)
        for (j = 0; j < m_ar; j++)
            phc[i * m_ar + j] = (double) 0.0;

    Time1 = omp_get_wtime();

    #pragma omp parallel
    {
        for(int i=0; i<m_ar; i++){
            for(int k=0; k<m_ar; k++){
                #pragma omp for
                for(int j=0; j<m_br; j++){
                    phc[i*m_ar+j] += pha[i*m_ar+k] * phb[k*m_br+j];
                }
            }
        }
    }

    Time2 = omp_get_wtime();
    sprintf(st, "Time: %3.3f seconds\n", Time2 - Time1);
    cout << st;
    output << st;

    cout << "Result matrix: " << endl;
    output << "Result matrix: " << endl;

    for (i = 0; i < 1; i++) {
        for (j = 0; j < min(10, m_br); j++) {
            cout << phc[j] << " ";
            output << phc[j] << " ";
        }
    }
    cout << endl;
    output << endl;

    free(pha);
    free(phb);
    free(phc);

    return output.str();
}

void handle_error(int retval) {
    printf("PAPI error %d: %s\n", retval, PAPI_strerror(retval));
    exit(1);
}

void init_papi() {
    int retval = PAPI_library_init(PAPI_VER_CURRENT);
    if (retval != PAPI_VER_CURRENT && retval < 0) {
        printf("PAPI library version mismatch!\n");
        exit(1);
    }
    if (retval < 0) handle_error(retval);

    cout << "PAPI Version Number: MAJOR: " << PAPI_VERSION_MAJOR(retval)
            << " MINOR: " << PAPI_VERSION_MINOR(retval)
            << " REVISION: " << PAPI_VERSION_REVISION(retval) << "\n";
}

void save_results(const string &outputDir, const stringstream &outputContent, const string &opType) {
    if (const string filename = generateFilename(outputDir, opType); writeToFile(filename, outputContent.str(), true)) {
        cout << "Results written to " << filename << endl;
    } else {
        cout << "Failed to write results to file" << endl;
    }
}

int main(int argc, char *argv[]) {
    char c;
    int lin, col, blockSize;
    int op;
    string outputDir = "assign1/output";
    string resultOutput;

    int EventSet = PAPI_NULL;
    long long values[2];
    int ret;

    stringstream outputContent;
    string opType;

    // Create output directory
    if (!createFolder(outputDir)) {
        cerr << "Failed to create output directory." << endl;
        return 1;
    }

    ret = PAPI_library_init(PAPI_VER_CURRENT);
    if (ret != PAPI_VER_CURRENT)
        cout << "FAIL" << endl;

    ret = PAPI_create_eventset(&EventSet);
    if (ret != PAPI_OK) cout << "ERROR: create eventset" << endl;

    ret = PAPI_add_event(EventSet, PAPI_L1_DCM);
    if (ret != PAPI_OK) cout << "ERROR: PAPI_L1_DCM" << endl;

    ret = PAPI_add_event(EventSet, PAPI_L2_DCM);
    if (ret != PAPI_OK) cout << "ERROR: PAPI_L2_DCM" << endl;

    if (argc > 1) {
        op = stoi(argv[1]);
        if (op < 1 || op > 5) {
            cerr << "Invalid multiplication type. Must be 1, 2, 3, 4 or 5." << endl;
            return 1;
        }
        if (argc < 3) {
            cerr << "Not enough arguments. Matrix size required." << endl;
            return 1;
        }

        lin = stoi(argv[2]);
        col = lin;

        if (lin <= 0 || col <= 0) {
            cerr << "Invalid matrix dimensions" << endl;
            return 1;
        }

        // set block size for block multiplication
        if (op == 3) {
            if (argc < 4) {
                cerr << "Block size required for block multiplication" << endl;
                return 1;
            }
            blockSize = stoi(argv[3]);
            if (blockSize <= 0) {
                cerr << "Invalid block size" << endl;
                return 1;
            }
        }


        // Start counting
        ret = PAPI_start(EventSet);
        if (ret != PAPI_OK) cout << "ERROR: Start PAPI" << endl;

        // Execute the selected operation and capture its output
        switch (op) {
            case 1:
                opType = "mult";
                outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                resultOutput = OnMult(lin, col);
                break;
            case 2:
                opType = "line_mult";
                outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                resultOutput = OnMultLine(lin, col);
                break;
            case 3:
                opType = "block_mult";
                outputContent << "Matrix Size: " << lin << " x " << col << "\nBlock Size: " << blockSize << "\n";
                resultOutput = OnMultBlock(lin, col, blockSize);
                break;
            case 4:
                opType = "line_mult_parallel1";
                outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                resultOutput = OnMultLineParallel1(lin, col);
                break;
            case 5:
                opType = "line_mult_parallel2";
                outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                resultOutput = OnMultLineParallel2(lin, col);
                break;
        }

        ret = PAPI_stop(EventSet, values);
        if (ret != PAPI_OK) cout << "ERROR: Stop PAPI" << endl;

        // Print PAPI metrics to console
        printf("L1 DCM: %lld \n", values[0]);
        printf("L2 DCM: %lld \n", values[1]);

        // Add PAPI metrics to the output content
        outputContent << resultOutput;
        outputContent << "L1 DCM: " << values[0] << "\n";
        outputContent << "L2 DCM: " << values[1] << "\n";
        outputContent << "\n";

        save_results(outputDir, outputContent, opType);

        ret = PAPI_reset(EventSet);
        if (ret != PAPI_OK)
            cout << "FAIL reset" << endl;
    } else {
        op = 1;
        do {
            cout << endl << "1. Multiplication" << endl;
            cout << "2. Line Multiplication" << endl;
            cout << "3. Block Multiplication" << endl;
            cout << "4. Line Multiplication Parallel 1" << endl;
            cout << "5. Line Multiplication Parallel 2" << endl;
            cout << "Selection?: ";
            cin >> op;
            if (op == 0)
                break;
            printf("Dimensions: lins=cols ? ");
            cin >> lin;
            col = lin;

            // Start counting
            ret = PAPI_start(EventSet);
            if (ret != PAPI_OK) cout << "ERROR: Start PAPI" << endl;

            // Execute the selected operation and capture its output
            switch (op) {
                case 1:
                    opType = "mult";
                    outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                    resultOutput = OnMult(lin, col);
                    break;
                case 2:
                    opType = "line_mult";
                    outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                    resultOutput = OnMultLine(lin, col);
                    break;
                case 3:
                    cout << "Block Size? ";
                    cin >> blockSize;
                    opType = "block_mult";
                    outputContent << "Matrix Size: " << lin << " x " << col << "\nBlock Size: " << blockSize << "\n";
                    resultOutput = OnMultBlock(lin, col, blockSize);
                    break;
                case 4:
                    opType = "line_mult_parallel1";
                    outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                    resultOutput = OnMultLineParallel1(lin, col);
                    break;
                case 5:
                    opType = "line_mult_parallel2";
                    outputContent << "Matrix Size: " << lin << " x " << col << "\n";
                    resultOutput = OnMultLineParallel2(lin, col);
                    break;
            }

            ret = PAPI_stop(EventSet, values);
            if (ret != PAPI_OK) cout << "ERROR: Stop PAPI" << endl;

            // Print PAPI metrics to console
            printf("L1 DCM: %lld \n", values[0]);
            printf("L2 DCM: %lld \n", values[1]);

            // Add PAPI metrics to the output content
            outputContent << resultOutput;
            outputContent << "L1 DCM: " << values[0] << "\n";
            outputContent << "L2 DCM: " << values[1] << "\n";
            outputContent << "\n";

            ret = PAPI_reset(EventSet);
            if (ret != PAPI_OK)
                cout << "FAIL reset" << endl;

            save_results(outputDir, outputContent, opType);
        } while (op != 0);
    }

    ret = PAPI_remove_event(EventSet, PAPI_L1_DCM);
    if (ret != PAPI_OK)
        cout << "FAIL remove event" << endl;

    ret = PAPI_remove_event(EventSet, PAPI_L2_DCM);
    if (ret != PAPI_OK)
        cout << "FAIL remove event" << endl;

    ret = PAPI_destroy_eventset(&EventSet);
    if (ret != PAPI_OK)
        cout << "FAIL destroy" << endl;

    return 0;
}


