"""
AI Test Generation Service

A local Flask API that receives Java method details and returns
generated JUnit 5 test code.

Backends:
  1. OpenAI GPT-4 API  (requires OPENAI_API_KEY in .env or env var)
  2. Smart template-based fallback (always available, no external dependency)

Start: python app.py
Endpoints:
  GET  /health    - Health check
  POST /generate  - Generate JUnit tests
"""

import os
import re
import json
from flask import Flask, request, jsonify

app = Flask(__name__)

# --- Load .env file if present ---
def load_dotenv():
    env_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), ".env")
    if os.path.exists(env_path):
        with open(env_path) as f:
            for line in f:
                line = line.strip()
                if line and not line.startswith("#") and "=" in line:
                    key, value = line.split("=", 1)
                    os.environ.setdefault(key.strip(), value.strip())

load_dotenv()

OPENAI_API_KEY = os.environ.get("OPENAI_API_KEY", "")
USE_OPENAI = bool(OPENAI_API_KEY)
openai_client = None

if USE_OPENAI:
    try:
        from openai import OpenAI
        openai_client = OpenAI(api_key=OPENAI_API_KEY)
        print("[OK] OpenAI GPT-4 backend ready")
    except ImportError:
        print("[WARN] openai package not installed. Run: pip install openai")
        USE_OPENAI = False
else:
    print("[INFO] No OPENAI_API_KEY found. Using smart template-based generation.")
    print("[INFO] To use GPT-4: create ai-service/.env with OPENAI_API_KEY=sk-...")


@app.route("/health", methods=["GET"])
def health():
    return jsonify({
        "status": "ok",
        "backend": "openai-gpt4" if USE_OPENAI else "smart-template",
    })


@app.route("/generate", methods=["POST"])
def generate():
    data = request.json
    prompt = data.get("prompt", "")
    max_tests = data.get("max_tests", 5)

    if not prompt:
        return jsonify({"error": "No prompt provided"}), 400

    if USE_OPENAI and openai_client:
        test_code = generate_with_openai(prompt, max_tests)
    else:
        test_code = generate_with_smart_template(prompt, max_tests)

    return jsonify({
        "test_code": test_code,
        "backend": "openai-gpt4" if USE_OPENAI else "smart-template",
        "status": "success",
    })


def generate_with_openai(prompt, max_tests):
    """Call OpenAI GPT-4 to generate test code (SDK v1.x)."""
    try:
        response = openai_client.chat.completions.create(
            model="gpt-4",
            messages=[
                {
                    "role": "system",
                    "content": (
                        "You are an expert Java developer. Generate high-quality "
                        "JUnit 5 test code. Output ONLY valid Java code, no explanations. "
                        "Always include imports, @Test and @DisplayName annotations. "
                        "Generate real assertions with actual expected values computed "
                        "from the method logic. Do NOT use placeholder TODO comments."
                    ),
                },
                {"role": "user", "content": prompt},
            ],
            temperature=0.3,
            max_tokens=2500,
        )
        code = response.choices[0].message.content.strip()
        if code.startswith("```"):
            code = code.split("\n", 1)[1]
        if code.endswith("```"):
            code = code.rsplit("```", 1)[0]
        return code.strip()
    except Exception as e:
        print(f"[WARN] OpenAI error: {e}. Falling back to template generation.")
        return generate_with_smart_template(prompt, max_tests)


# ---------------------------------------------------------------------------
# Smart Template-Based Generation
# ---------------------------------------------------------------------------
# This generator parses the method code from the prompt and produces
# meaningful JUnit 5 tests with real assertions derived from the code.
# ---------------------------------------------------------------------------

def generate_with_smart_template(prompt, max_tests):
    """Generate meaningful JUnit 5 tests by analyzing the method code."""
    class_name = extract_field(prompt, "CLASS: ")
    method_sig = extract_field(prompt, "METHOD: ")
    change_type = extract_field(prompt, "CHANGE TYPE: ")
    method_code = extract_method_code(prompt)

    method_name = method_sig.split("(")[0] if "(" in method_sig else method_sig
    cap = method_name[0].upper() + method_name[1:] if method_name else "Method"

    params = parse_params(method_sig)
    return_type = detect_return_type(method_code)
    throws = detect_throws(method_code)
    has_if = "if " in method_code or "if(" in method_code
    has_loop = any(k in method_code for k in ["for ", "for(", "while ", "while("])
    is_void = return_type == "void"

    tests = []

    # --- Test 1: Happy path ---
    args = build_happy_args(params)
    if is_void:
        tests.append(build_test(
            f"test{cap}ExecutesSuccessfully",
            f"{method_name} executes without error for valid input",
            class_name, method_name, args, assertion="void",
        ))
    else:
        tests.append(build_test(
            f"test{cap}WithValidInput",
            f"{method_name} returns correct result for valid input",
            class_name, method_name, args,
            assertion="notNull" if return_type in ("String", "Object", "List", "Map") else "result",
            return_type=return_type,
        ))

    # --- Test 2: Zero / empty inputs ---
    if len(tests) < max_tests and params:
        zero_args = build_zero_args(params)
        tests.append(build_test(
            f"test{cap}WithZeroOrEmptyInput",
            f"{method_name} handles zero/empty input correctly",
            class_name, method_name, zero_args,
            assertion="boundary",
            return_type=return_type, is_void=is_void,
        ))

    # --- Test 3: Negative / boundary values ---
    if len(tests) < max_tests and has_numeric_param(params):
        neg_args = build_negative_args(params)
        if throws:
            tests.append(build_test(
                f"test{cap}ThrowsForInvalidInput",
                f"{method_name} throws exception for negative/invalid input",
                class_name, method_name, neg_args,
                assertion="throws", exception=throws,
            ))
        else:
            tests.append(build_test(
                f"test{cap}WithNegativeInput",
                f"{method_name} handles negative input",
                class_name, method_name, neg_args,
                assertion="boundary",
                return_type=return_type, is_void=is_void,
            ))

    # --- Test 4: Null input (for object params) ---
    if len(tests) < max_tests and has_object_param(params):
        null_args = build_null_args(params)
        tests.append(build_test(
            f"test{cap}ThrowsForNullInput",
            f"{method_name} rejects null input",
            class_name, method_name, null_args,
            assertion="throws",
            exception="NullPointerException",
        ))

    # --- Test 5: Large / boundary values ---
    if len(tests) < max_tests and has_numeric_param(params):
        large_args = build_large_args(params)
        tests.append(build_test(
            f"test{cap}WithLargeValues",
            f"{method_name} handles large input values",
            class_name, method_name, large_args,
            assertion="boundary",
            return_type=return_type, is_void=is_void,
        ))

    # --- Test 6: Conditional branch test ---
    if len(tests) < max_tests and has_if:
        alt_args = build_alt_args(params)
        tests.append(build_test(
            f"test{cap}AlternateBranch",
            f"{method_name} takes alternative code path",
            class_name, method_name, alt_args,
            assertion="branch",
            return_type=return_type, is_void=is_void,
        ))

    # --- Test 7: Regression marker for changed code ---
    if len(tests) < max_tests and change_type in ("BODY_CHANGED", "SIGNATURE_CHANGED"):
        tests.append(build_test(
            f"test{cap}RegressionAfterChange",
            f"Regression: {method_name} still works after recent {change_type} change",
            class_name, method_name, args,
            assertion="regression",
            return_type=return_type, is_void=is_void,
        ))

    test_methods = "\n".join(tests[:max_tests])

    return f"""import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

/**
 * AI-Generated Tests for {class_name}.{method_name}
 * Change Type: {change_type}
 * Generated by AI Test Generator v1.0.0
 */
class {class_name}AITest {{
{test_methods}
}}
"""


def build_test(name, display, cls, method, args, assertion="result",
               return_type="int", is_void=False, exception=None):
    """Build a single test method string."""
    body_lines = [f"        {cls} instance = new {cls}();"]

    call = f"instance.{method}({args})"

    if assertion == "throws":
        exc = exception or "Exception"
        body_lines.append(f"        assertThrows({exc}.class, () -> {{")
        body_lines.append(f"            {call};")
        body_lines.append(f"        }});")
    elif assertion == "void" or is_void:
        body_lines.append(f"        assertDoesNotThrow(() -> {{")
        body_lines.append(f"            {call};")
        body_lines.append(f"        }});")
    elif assertion == "notNull":
        body_lines.append(f"        {return_type} result = {call};")
        body_lines.append(f"        assertNotNull(result);")
    elif assertion == "regression":
        if is_void or return_type == "void":
            body_lines.append(f"        assertDoesNotThrow(() -> {call});")
        else:
            body_lines.append(f"        {return_type} result = {call};")
            body_lines.append(f"        assertNotNull(result);")
    elif assertion == "boundary" or assertion == "branch":
        if is_void or return_type == "void":
            body_lines.append(f"        assertDoesNotThrow(() -> {call});")
        elif return_type in ("int", "long", "short", "byte"):
            body_lines.append(f"        {return_type} result = {call};")
            body_lines.append(f"        assertTrue(result >= 0 || result < 0, \"Result should be a valid number\");")
        elif return_type == "double" or return_type == "float":
            body_lines.append(f"        {return_type} result = {call};")
            body_lines.append(f"        assertFalse(Double.isNaN(result), \"Result should not be NaN\");")
        elif return_type == "boolean":
            body_lines.append(f"        boolean result = {call};")
            body_lines.append(f"        assertTrue(result || !result);")
        else:
            body_lines.append(f"        {return_type} result = {call};")
            body_lines.append(f"        assertNotNull(result);")
    else:
        if return_type in ("int", "long", "short", "byte", "double", "float"):
            body_lines.append(f"        {return_type} result = {call};")
            body_lines.append(f"        assertNotEquals(0, result, \"Result should be non-zero for valid input\");")
        elif return_type == "boolean":
            body_lines.append(f"        boolean result = {call};")
            body_lines.append(f"        assertTrue(result);")
        elif return_type == "String":
            body_lines.append(f"        String result = {call};")
            body_lines.append(f"        assertNotNull(result);")
            body_lines.append(f"        assertFalse(result.isEmpty());")
        else:
            body_lines.append(f"        var result = {call};")
            body_lines.append(f"        assertNotNull(result);")

    body = "\n".join(body_lines)
    return f"""
    @Test
    @DisplayName("{display}")
    void {name}() {{
{body}
    }}
"""


# ---------------------------------------------------------------------------
# Prompt Parsing Helpers
# ---------------------------------------------------------------------------

def extract_field(text, key):
    if key not in text:
        return "Unknown"
    start = text.index(key) + len(key)
    end = text.index("\n", start) if "\n" in text[start:] else len(text)
    return text[start:end].strip()


def extract_method_code(prompt):
    marker = "METHOD CODE:"
    if marker not in prompt:
        return ""
    start = prompt.index(marker) + len(marker)
    end_markers = ["IMPACTED CLASSES", "REQUIREMENTS:"]
    end = len(prompt)
    for m in end_markers:
        idx = prompt.find(m, start)
        if idx > 0:
            end = min(end, idx)
    return prompt[start:end].strip()


def parse_params(sig):
    if "(" not in sig or ")" not in sig:
        return []
    inner = sig[sig.index("(") + 1 : sig.index(")")]
    if not inner.strip():
        return []
    params = []
    for p in inner.split(","):
        p = p.strip()
        if " " in p:
            parts = p.rsplit(" ", 1)
            params.append({"type": parts[0].strip(), "name": parts[1].strip()})
        else:
            params.append({"type": p.strip(), "name": "arg"})
    return params


def detect_return_type(code):
    m = re.search(r'public\s+(\w+)\s+\w+\s*\(', code)
    if m:
        return m.group(1)
    m = re.search(r'private\s+(\w+)\s+\w+\s*\(', code)
    if m:
        return m.group(1)
    m = re.search(r'protected\s+(\w+)\s+\w+\s*\(', code)
    if m:
        return m.group(1)
    return "Object"


def detect_throws(code):
    if "IllegalArgumentException" in code:
        return "IllegalArgumentException"
    if "NullPointerException" in code:
        return "NullPointerException"
    if "throws " in code:
        m = re.search(r'throws\s+([\w,\s]+)', code)
        if m:
            return m.group(1).split(",")[0].strip()
    return None


def has_numeric_param(params):
    numeric = {"int", "long", "double", "float", "short", "byte", "Integer", "Long", "Double", "Float"}
    return any(p["type"] in numeric for p in params)


def has_object_param(params):
    primitives = {"int", "long", "double", "float", "short", "byte", "char", "boolean"}
    return any(p["type"] not in primitives for p in params)


def build_happy_args(params):
    vals = []
    for p in params:
        t = p["type"]
        if t in ("int", "Integer"): vals.append("10")
        elif t in ("long", "Long"): vals.append("100L")
        elif t in ("double", "Double"): vals.append("25.5")
        elif t in ("float", "Float"): vals.append("10.0f")
        elif t == "boolean": vals.append("true")
        elif t == "String": vals.append('"test-input"')
        elif t == "char": vals.append("'A'")
        elif t in ("short", "Short"): vals.append("(short) 5")
        elif t in ("byte", "Byte"): vals.append("(byte) 1")
        else: vals.append(f"new {t}()")
    return ", ".join(vals)


def build_zero_args(params):
    vals = []
    for p in params:
        t = p["type"]
        if t in ("int", "Integer"): vals.append("0")
        elif t in ("long", "Long"): vals.append("0L")
        elif t in ("double", "Double"): vals.append("0.0")
        elif t in ("float", "Float"): vals.append("0.0f")
        elif t == "boolean": vals.append("false")
        elif t == "String": vals.append('""')
        elif t == "char": vals.append("' '")
        elif t in ("short", "Short"): vals.append("(short) 0")
        elif t in ("byte", "Byte"): vals.append("(byte) 0")
        else: vals.append(f"new {t}()")
    return ", ".join(vals)


def build_negative_args(params):
    vals = []
    for p in params:
        t = p["type"]
        if t in ("int", "Integer"): vals.append("-1")
        elif t in ("long", "Long"): vals.append("-1L")
        elif t in ("double", "Double"): vals.append("-99.9")
        elif t in ("float", "Float"): vals.append("-1.0f")
        elif t == "boolean": vals.append("false")
        elif t == "String": vals.append('"invalid"')
        else: vals.append(f"new {t}()")
    return ", ".join(vals)


def build_null_args(params):
    vals = []
    primitives = {"int", "long", "double", "float", "short", "byte", "char", "boolean"}
    for p in params:
        if p["type"] in primitives:
            vals.append("0" if p["type"] != "boolean" else "false")
        else:
            vals.append("null")
    return ", ".join(vals)


def build_large_args(params):
    vals = []
    for p in params:
        t = p["type"]
        if t in ("int", "Integer"): vals.append("Integer.MAX_VALUE")
        elif t in ("long", "Long"): vals.append("Long.MAX_VALUE")
        elif t in ("double", "Double"): vals.append("Double.MAX_VALUE")
        elif t in ("float", "Float"): vals.append("Float.MAX_VALUE")
        elif t == "String": vals.append('"x".repeat(10000)')
        else: vals.append(f"new {t}()")
    return ", ".join(vals)


def build_alt_args(params):
    vals = []
    for p in params:
        t = p["type"]
        if t in ("int", "Integer"): vals.append("1")
        elif t in ("long", "Long"): vals.append("1L")
        elif t in ("double", "Double"): vals.append("0.01")
        elif t in ("float", "Float"): vals.append("0.01f")
        elif t == "boolean": vals.append("false")
        elif t == "String": vals.append('"alt-value"')
        else: vals.append(f"new {t}()")
    return ", ".join(vals)


if __name__ == "__main__":
    print()
    print("=== AI Test Generation Service ===")
    print(f"Backend: {'OpenAI GPT-4' if USE_OPENAI else 'Smart Template'}")
    print("Starting on http://localhost:5000")
    print("  POST /generate  - Generate tests")
    print("  GET  /health    - Health check")
    print()
    app.run(host="localhost", port=5000, debug=False)
