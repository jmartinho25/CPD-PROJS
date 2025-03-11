CC = g++
CFLAGS = -O2 -fopenmp
LIBS = -lpapi

SRC_DIR = assign1/src
BUILD_DIR = assign1/build
OUTPUT_DIR = assign1/output

TARGET = matrixproduct

# List of matrix sizes
SIZES = 600 1000 1400 1800 2200 2600 3000

LARGE_SIZES = 4096 6144 8192 10240

# Block sizes for block multiplication
BLOCK_SIZES = 128 256 512

all: directories $(BUILD_DIR)/$(TARGET)

directories:
	mkdir -p $(BUILD_DIR)
	mkdir -p $(OUTPUT_DIR)

$(BUILD_DIR)/$(TARGET): $(SRC_DIR)/matrixproduct.cpp
	$(CC) $(CFLAGS) $< -o $@ $(LIBS)

run: $(BUILD_DIR)/$(TARGET)
	$(BUILD_DIR)/$(TARGET)

run_mult: $(BUILD_DIR)/$(TARGET)
	@echo "Running standard multiplication evaluation"
	@for size in $(SIZES); do \
		echo "Matrix size: $$size x $$size"; \
		$(BUILD_DIR)/$(TARGET) 1 $$size; \
	done
	@echo "All standard multiplication runs completed. Results saved in $(OUTPUT_DIR)/mult.txt"

run_line: $(BUILD_DIR)/$(TARGET)
	@echo "Running line multiplication evaluation"
	@for size in $(SIZES); do \
		echo "Matrix size: $$size x $$size"; \
		$(BUILD_DIR)/$(TARGET) 2 $$size; \
	done
	@for size in $(LARGE_SIZES); do \
    		echo "Matrix size: $$size x $$size"; \
    		$(BUILD_DIR)/$(TARGET) 2 $$size; \
    	done
	@echo "All line multiplication tests completed. Results saved in $(OUTPUT_DIR)/line_mult.txt"

# Run block multiplication for all matrix sizes and block sizes
run_block: $(BUILD_DIR)/$(TARGET)
	@echo "Running block multiplication evaluation"
	@for size in $(LARGE_SIZES); do \
		for block in $(BLOCK_SIZES); do \
			echo "Matrix size: $$size x $$size, Block size: $$block"; \
			$(BUILD_DIR)/$(TARGET) 3 $$size $$block; \
		done; \
	done
	@echo "All block multiplication tests completed. Results saved in $(OUTPUT_DIR)/block_mult.txt"

run_parallel_line1: $(BUILD_DIR)/$(TARGET)
	@echo "Running parallel line 1 multiplication evaluation"
	@for size in $(SIZES); do \
		echo "Matrix size: $$size x $$size"; \
		$(BUILD_DIR)/$(TARGET) 4 $$size; \
	done
	@for size in $(LARGE_SIZES); do \
    		echo "Matrix size: $$size x $$size"; \
    		$(BUILD_DIR)/$(TARGET) 4 $$size; \
    	done
	@echo "All parallel line 1 multiplication tests completed. Results saved in $(OUTPUT_DIR)/parallel_line1_mult.txt"

run_parallel_line2: $(BUILD_DIR)/$(TARGET)
	@echo "Running parallel line 2 multiplication evaluation"
	@for size in $(SIZES); do \
		echo "Matrix size: $$size x $$size"; \
		$(BUILD_DIR)/$(TARGET) 5 $$size; \
	done
	@for size in $(LARGE_SIZES); do \
    		echo "Matrix size: $$size x $$size"; \
    		$(BUILD_DIR)/$(TARGET) 5 $$size; \
    	done
	@echo "All parallel line 2 multiplication tests completed. Results saved in $(OUTPUT_DIR)/parallel_line2_mult.txt"
# Run all multiplication types
run_all: run_mult run_line run_block
	@echo "All multiplication evaluations completed."

clean:
	rm -rf $(BUILD_DIR)
	rm -f $(OUTPUT_DIR)/*.txt

.PHONY: all run run_mult run_line run_block run_all run_parallel_line1 run_parallel_line2 lean directories