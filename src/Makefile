.PHONY: build run clean

SRC_DIR=.
OUT_DIR=out
LIB_DIR=libs

build:
	mkdir -p $(OUT_DIR)
	javac -cp "$(LIB_DIR)/*" -d $(OUT_DIR) $(SRC_DIR)/*.java

run:
	java -cp "$(OUT_DIR):$(LIB_DIR)/*" Tema1 $(ARGS)

clean:
	rm -rf $(OUT_DIR)
