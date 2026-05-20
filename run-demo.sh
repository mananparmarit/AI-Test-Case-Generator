#!/bin/bash
# =============================================================
# AI Test Generator - Demo Runner (Linux/Mac)
# =============================================================

echo ""
echo "============================================"
echo "  AI Test Generator - Full Demo"
echo "============================================"
echo ""

# Check if JAR exists
if [ ! -f "target/ai-test-generator.jar" ]; then
    echo "[ERROR] JAR not found. Building first..."
    mvn clean package -q -DskipTests
    if [ $? -ne 0 ]; then
        echo "[ERROR] Build failed."
        exit 1
    fi
    echo "[OK] Build successful."
    echo ""
fi

# Start AI service in background
echo "[Step 1] Starting AI service..."
python3 ai-service/app.py &
AI_PID=$!
sleep 2

if curl -s http://localhost:5000/health > /dev/null 2>&1; then
    echo "[OK] AI service running on http://localhost:5000"
else
    echo "[WARN] AI service did not start. Using built-in template generator."
fi
echo ""

# Run the tool
echo "[Step 2] Running AI Test Generator on demo project..."
echo "-----------------------------------------------"
echo ""

java -jar target/ai-test-generator.jar \
    --project demo-project \
    --files "src/main/java/com/example/service/OrderService.java,src/main/java/com/example/service/DiscountService.java,src/main/java/com/example/service/PaymentService.java" \
    --no-stage

echo ""
echo "-----------------------------------------------"
echo ""
echo "[Step 3] Generated test files:"
echo ""

find demo-project/src/test/java -name "*.java" 2>/dev/null | while read f; do
    echo "=== $(basename "$f") ==="
    cat "$f"
    echo ""
    echo "-----------------------------------------------"
    echo ""
done

# Kill AI service
kill $AI_PID 2>/dev/null

echo "============================================"
echo "  Demo Complete!"
echo "============================================"
echo ""
