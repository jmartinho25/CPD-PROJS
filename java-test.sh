#!/bin/bash

mkdir -p assign1/output

# Compile Java code
echo "Compiling code"
javac -d assign1/build assign1/src/App.java

# Matrix sizes as specified in the requirements
SIZES=(600 1000 1400 1800 2200 2600 3000)

# Function to run tests
run_tests() {
    local mult_type=$1
    local type_name=$2
    local output_file="assign1/output/java_${type_name}.txt"
    
    echo "Running Java $type_name multiplication tests..."
    
    # Clear output file
    > "$output_file"
    
    for size in "${SIZES[@]}"; do
        echo "Matrix size: ${size}x${size}"
        echo "Matrix size: ${size}x${size}" >> "$output_file"
        

        java -cp assign1/build App "$mult_type" "$size" >> "$output_file"
        echo "" >> "$output_file"
    done
    
    echo "Tests completed. Results saved in $output_file"
}

run_tests 2 "mult_line"