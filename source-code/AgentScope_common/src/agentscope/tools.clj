(ns agentscope.tools
  "AgentTool implementations shared by the AgentScope_gemini and
   AgentScope_ollama examples:
     - getWeather            – stub weather lookup
     - list_dir              – list files in a directory
     - read_file             – read a file's contents (with optional line limit)
     - recursive-file-search – recursively search for files matching a string
     - math-eval             – evaluate arithmetic expressions

   Tools are defined entirely in Clojure by implementing the AgentTool
   interface with reify.  AgentTool requires four methods:
     getName        – the function name the LLM will call
     getDescription – natural-language description for the LLM
     getParameters  – JSON-schema map describing the input parameters
     callAsync      – executes the tool, returns Mono<ToolResultBlock>

   The file tools are sandboxed: an LLM may only touch paths inside the
   directory the program was started from."
  (:require [clojure.string :as str])
  (:import [io.agentscope.core.message ToolResultBlock]
           [io.agentscope.core.tool AgentTool]
           [reactor.core.publisher Mono]
           [java.io File]))

(defn- text-result [s]
  (Mono/just (ToolResultBlock/text s)))

;;; ── Sandbox helpers ────────────────────────────────────────────────────────

(def ^:private sandbox-root
  (delay (.getCanonicalFile (File. (System/getProperty "user.dir")))))

(defn resolve-in-sandbox
  "Resolve PATH (relative paths are relative to the sandbox root) and return
   the canonical File when it lies inside the sandbox root, else nil.
   Canonicalization collapses `..` and symlinks, so `../../etc/passwd` and
   symlinks pointing outside the root are both rejected."
  ([path] (resolve-in-sandbox @sandbox-root path))
  ([^File root path]
   (let [f        (File. (str path))
         f        (if (.isAbsolute f) f (File. root (str path)))
         canon    (.getCanonicalFile f)
         root-str (.getPath root)
         c-str    (.getPath canon)]
     (when (or (= c-str root-str)
               (str/starts-with? c-str (str root-str File/separator)))
       canon))))

(defn- outside-sandbox-msg [path]
  (str "Error: access denied – '" path "' is outside the project directory."))

;;; ── Tools ──────────────────────────────────────────────────────────────────

(defn weather-tool
  "Returns an AgentTool implementation for a stub weather lookup."
  []
  (reify AgentTool
    (getName [_] "getWeather")
    (getDescription [_] "Get the current weather for a specified city")
    (getParameters [_]
      {"type"       "object"
       "properties" {"city" {"type"        "string"
                             "description" "The name of the city"}}
       "required"   ["city"]})
    (callAsync [_ param]
      (let [city (get (.getInput param) "city")]
        (text-result (str city " weather: Sunny, 25°C"))))))

(defn list-dir-tool
  "Returns an AgentTool that lists entries in a directory."
  []
  (reify AgentTool
    (getName [_] "list_dir")
    (getDescription [_] "List files and subdirectories at the given path. Defaults to the current working directory when no path is supplied. Only paths inside the project directory are allowed.")
    (getParameters [_]
      {"type"       "object"
       "properties" {"path" {"type"        "string"
                             "description" "Directory path to list (defaults to current directory)"}}
       "required"   []})
    (callAsync [_ param]
      (let [path (or (get (.getInput param) "path") ".")
            dir  (resolve-in-sandbox path)]
        (text-result
         (cond
           (nil? dir)              (outside-sandbox-msg path)
           (not (.isDirectory dir)) (str "Error: not a directory: " path)
           :else
           (->> (.listFiles dir)
                (sort-by #(.getName ^File %))
                (map #(if (.isDirectory ^File %) (str (.getName ^File %) "/") (.getName ^File %)))
                (str/join "\n"))))))))

(defn read-file-tool
  "Returns an AgentTool that reads a file, optionally limiting output to N lines."
  []
  (reify AgentTool
    (getName [_] "read_file")
    (getDescription [_] "Read the contents of a file inside the project directory. Optionally restrict output to the first max_lines lines.")
    (getParameters [_]
      {"type"       "object"
       "properties" {"path"      {"type"        "string"
                                  "description" "Path to the file to read"}
                     "max_lines" {"type"        "integer"
                                  "description" "Maximum number of lines to return (optional, returns all lines when omitted)"}}
       "required"   ["path"]})
    (callAsync [_ param]
      (let [input     (.getInput param)
            path      (get input "path")
            max-lines (get input "max_lines")
            f         (when path (resolve-in-sandbox path))]
        (text-result
         (cond
           (nil? path) "Error: missing required parameter 'path'."
           (nil? f)    (outside-sandbox-msg path)
           :else
           (try
             (let [lines (str/split-lines (slurp f))]
               (str/join "\n" (if max-lines (take max-lines lines) lines)))
             (catch Exception e
               (str "Error reading file: " (.getMessage e))))))))))

(def ^:private max-search-results 200)
(def ^:private max-search-depth 12)

(defn find-files
  "Return up to max-search-results paths of files under ROOT-DIR whose names
   contain SEARCH-STR, descending at most max-search-depth levels and never
   following symlinked directories."
  [^File root-dir search-str]
  (letfn [(walk [^File dir depth]
            (when (and (<= depth max-search-depth)
                       (.isDirectory dir)
                       (not (java.nio.file.Files/isSymbolicLink (.toPath dir))))
              (lazy-seq
               (mapcat (fn [^File f]
                         (if (.isDirectory f)
                           (walk f (inc depth))
                           (when (str/includes? (.getName f) search-str)
                             [(.getPath f)])))
                       (sort-by #(.getName ^File %) (.listFiles dir))))))]
    (take max-search-results (walk root-dir 0))))

(defn recursive-file-search-tool
  "Returns an AgentTool that recursively searches for files matching a search string."
  []
  (reify AgentTool
    (getName [_] "recursive-file-search")
    (getDescription [_] (str "Recursively search for files whose names contain the search string. Start search from the current working directory by default, or from an optional start_path inside the project directory. Returns at most "
                             max-search-results " results."))
    (getParameters [_]
      {"type"       "object"
       "properties" {"search_string" {"type"        "string"
                                       "description" "String to search for in file names"}
                     "start_path"    {"type"        "string"
                                       "description" "Directory path to start the search from (defaults to current directory)"}}
       "required"   ["search_string"]})
    (callAsync [_ param]
      (let [input      (.getInput param)
            search-str (or (get input "search_string") "")
            start-path (or (get input "start_path") ".")
            start-dir  (resolve-in-sandbox start-path)]
        (text-result
         (if (nil? start-dir)
           (outside-sandbox-msg start-path)
           (try
             (let [result (find-files start-dir search-str)]
               (if (empty? result)
                 (str "No files matching '" search-str "' found.")
                 (str/join "\n" result)))
             (catch Exception e
               (str "Error searching: " (.getMessage e))))))))))

;;; ── Arithmetic ─────────────────────────────────────────────────────────────
;;
;; A small recursive-descent parser with standard operator precedence:
;;   expr   := term   (('+' | '-') term)*
;;   term   := factor (('*' | '/') factor)*
;;   factor := '-' factor | '(' expr ')' | number

(defn- tokenize [s]
  (let [tokens (re-seq #"\d+(?:\.\d+)?|[-+*/()]|\S" s)]
    (when-let [bad (first (remove #(re-matches #"\d+(?:\.\d+)?|[-+*/()]" %) tokens))]
      (throw (ex-info (str "unexpected character '" bad "'") {:token bad})))
    (when (empty? tokens)
      (throw (ex-info "empty expression" {})))
    (vec tokens)))

(defn- parse-number [tok]
  (if (str/includes? tok ".") (Double/parseDouble tok) (Long/parseLong tok)))

(declare ^:private parse-expr)

(defn- parse-factor [tokens i]
  (let [tok (get tokens i)]
    (cond
      (nil? tok) (throw (ex-info "unexpected end of expression" {}))
      (= tok "-") (let [[v j] (parse-factor tokens (inc i))] [(- v) j])
      (= tok "(") (let [[v j] (parse-expr tokens (inc i))]
                    (if (= (get tokens j) ")")
                      [v (inc j)]
                      (throw (ex-info "missing ')'" {}))))
      (re-matches #"\d+(?:\.\d+)?" tok) [(parse-number tok) (inc i)]
      :else (throw (ex-info (str "unexpected token '" tok "'") {:token tok})))))

(defn- parse-binary [sub-parser ops]
  (fn [tokens i]
    (loop [[acc j] (sub-parser tokens i)]
      (if-let [op (ops (get tokens j))]
        (let [[rhs k] (sub-parser tokens (inc j))]
          (recur [(op acc rhs) k]))
        [acc j]))))

(def ^:private parse-term (parse-binary parse-factor {"*" *, "/" /}))
(def ^:private parse-expr* (parse-binary parse-term {"+" +, "-" -}))
(defn- parse-expr [tokens i] (parse-expr* tokens i))

(defn- format-number [n]
  (cond
    (ratio? n)  (str (double n))
    (and (float? n) (== n (Math/rint n)) (< (Math/abs (double n)) 1e15)) (str (long n))
    :else       (str n)))

(defn eval-arithmetic
  "Evaluate an arithmetic expression string using standard precedence.
   Supports + - * /, parentheses, unary minus, integers and decimals.
   Returns the result as a string; throws ExceptionInfo on malformed input."
  [expr]
  (let [tokens (tokenize (str expr))
        [v j]  (parse-expr tokens 0)]
    (when (< j (count tokens))
      (throw (ex-info (str "unexpected token '" (get tokens j) "'") {})))
    (format-number v)))

(defn math-eval-tool
  "Returns an AgentTool that evaluates an arithmetic expression."
  []
  (reify AgentTool
    (getName [_] "math-eval")
    (getDescription [_] "Evaluate an arithmetic expression with standard operator precedence. Supports integers, decimals, parentheses and the operators +, -, *, /. Example: \"2 + 3 * 4\" returns 14.")
    (getParameters [_]
      {"type"       "object"
       "properties" {"expression" {"type"        "string"
                                    "description" "Arithmetic expression, e.g. \"(2 + 3) * 4 - 1.5\""}}
       "required"   ["expression"]})
    (callAsync [_ param]
      (let [expr (get (.getInput param) "expression")]
        (text-result
         (try
           (eval-arithmetic expr)
           (catch ArithmeticException e
             (str "Error evaluating expression: " (.getMessage e)))
           (catch Exception e
             (str "Error: invalid expression '" expr "': " (.getMessage e)))))))))

(defn all-tools
  "Return a seq of every tool defined in this namespace."
  []
  [(weather-tool) (list-dir-tool) (read-file-tool)
   (recursive-file-search-tool) (math-eval-tool)])
