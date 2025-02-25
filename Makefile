CC = g++
CFLAGS = -O2
LIBS = -lpapi

SRC_DIR = assign1/src
BUILD_DIR = assign1/build
OUTPUT_DIR = assign1/output

TARGET = matrixproduct

all: directories $(BUILD_DIR)/$(TARGET)

directories:
	mkdir -p $(BUILD_DIR)
	mkdir -p $(OUTPUT_DIR)

$(BUILD_DIR)/$(TARGET): $(SRC_DIR)/matrixproduct.cpp
	$(CC) $(CFLAGS) $< -o $@ $(LIBS)

run: $(BUILD_DIR)/$(TARGET)
	$(BUILD_DIR)/$(TARGET)

clean:
	rm -rf $(BUILD_DIR)

.PHONY: all run clean directories