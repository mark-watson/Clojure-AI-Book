(ns in-context-idioms.core
  "Clojure 1.13 map destructuring, selector, and information-oriented idioms
   applied to practical AI/LLM/RAG tasks.

   Inspired by Rich Hickey's Clojure/Conj 2026 keynote, 'In Context'."
  (:require [clojure.string :as str])
  (:gen-class))

;; ============================================================================
;; 1. Fail Fast on Missing Keys with :keys! and :strs! (Clojure 1.13)
;; ============================================================================

(defn call-model
  "Validate required LLM request keys at the function boundary.
   Uses :keys! so missing :model, :prompt, or :api-key throws immediately,
   while `& :api-key` requires :api-key without binding a local variable."
  [{:keys! [model prompt & :api-key]
    :keys [temperature]
    :or {temperature 0.2}}]
  {:model model
   :prompt prompt
   :temperature temperature})

(defn parse-json-response
  "Validate a decoded JSON response map with string keys using :strs!.
   Throws if \"id\" or \"content\" is absent."
  [{:strs! [id content]
    :strs [finish_reason]
    :or {finish_reason "stop"}}]
  {:id id
   :content content
   :finish-reason finish_reason})

;; ============================================================================
;; 2. Collect Missing Requirements with :missing (Clojure 1.13)
;; ============================================================================

(defn check-tool-args
  "Validate agent tool-call arguments without throwing.
   Absent required keys (including nested keys) are collected into :missing
   so the agent can return structured feedback to the LLM for a retry."
  [{:keys! [query limit]
    :missing missing-keys}]
  (if (seq missing-keys)
    {:status :retry
     :missing missing-keys}
    {:status :ok
     :query query
     :limit limit}))

(defn check-nested-tool-args
  "Demonstrate nested :missing collection for structured tool arguments."
  [{:keys! [tool]
    {:keys! [query top-k]} :params
    :missing missing-keys}]
  (if (seq missing-keys)
    {:status :retry
     :missing missing-keys}
    {:status :ok
     :tool tool
     :query query
     :top-k top-k}))

;; ============================================================================
;; 3. Prune Maps with :select and Apply Deep Defaults with :all (Clojure 1.13)
;; ============================================================================

(defn prepare-api-body
  "Strip internal metadata before sending a payload to a strict REST API.
   :select builds a map containing only the named keys plus :or defaults."
  [{:keys [model messages temperature & :max-tokens]
    :or {temperature 0.0 :max-tokens 1024}
    :select api-payload}]
  api-payload)

(defn normalize-config
  "Fill in defaults (including nested defaults) while keeping all caller-supplied
   extra keys using :all."
  [{:keys [timeout-ms retries]
    {:keys [backoff-ms]
     :or {backoff-ms 250}} :retry-policy
    :or {timeout-ms 5000 retries 3}
    :all full-config}]
  full-config)

;; ============================================================================
;; 4. Preserve Unknown Fields with :excess (Clojure 1.13)
;; ============================================================================

(defn split-llm-response
  "Separate known response fields from provider-specific metadata so extra
   fields can be logged, audited, or forwarded without rejecting the payload."
  [{:keys! [id model]
    :keys [usage]
    :select core-data
    :excess extra-data}]
  {:core core-data
   :extra extra-data})

;; ============================================================================
;; 5. Build Reusable Shapers with clojure.core/selector (Clojure 1.13)
;; ============================================================================

(def normalize-doc
  "Multi-directive selector that returns a map of :select, :excess, and
   (when absent) :missing for each raw RAG document."
  (selector
    {:keys! [id text]
     :keys [source]
     :or {source "unknown"}
     :select doc
     :missing missing
     :excess extra}))

(def select-doc-core
  "Single-directive selector that returns only the pruned :select map."
  (selector
    {:keys [id text source]
     :or {source "unknown"}
     :select doc}))

(defn ingest-raw-docs
  "Apply the reusable normalize-doc selector across a sequence of raw documents."
  [raw-docs]
  (mapv normalize-doc raw-docs))

;; ============================================================================
;; 6. Avoid Key Collisions with Namespaced Keywords
;; ============================================================================

(defn merge-rag-context
  "Combine facts from document, vector search, and LLM contexts into one flat
   map without overwriting :id or :text."
  [doc-map search-map llm-map]
  (merge doc-map search-map llm-map))

(defn format-hit
  "Destructure a merged multi-context map cleanly with namespaced keys."
  [{:doc/keys [id text]
    :search/keys [score]
    :llm/keys [summary]}]
  {:id id
   :score score
   :summary summary
   :snippet (subs text 0 (min 40 (count text)))})

;; ============================================================================
;; 7. Open Polymorphism with defmulti and derive
;; ============================================================================

(derive :provider/ollama :provider/local)
(derive :provider/gemini :provider/cloud)
(derive :provider/openai :provider/cloud)

(defmulti invoke-llm
  "Dispatch LLM requests by :provider using an open, extensible hierarchy."
  :provider)

(defmethod invoke-llm :provider/local
  [{:keys [provider model prompt]}]
  {:endpoint :localhost
   :provider provider
   :model model
   :prompt prompt})

(defmethod invoke-llm :provider/cloud
  [{:keys [provider model prompt]}]
  {:endpoint :remote
   :provider provider
   :model model
   :prompt prompt})

(defmethod invoke-llm :default
  [{:keys [provider model]}]
  {:endpoint :unknown
   :provider provider
   :model model})

;; ============================================================================
;; 8. Context-Independent Pipelines with Transducers
;; ============================================================================

(def clean-chunks
  "Reusable transducer pipeline that trims whitespace, drops blank strings,
   and keeps chunks of at least 20 characters."
  (comp
    (map str/trim)
    (remove str/blank?)
    (filter #(>= (count %) 20))))

(defn ingest-vector
  "Materialize cleaned chunks into a vector using `into`."
  [raw-chunks]
  (into [] clean-chunks raw-chunks))

(defn count-valid-chars
  "Count total characters across valid chunks without intermediate collections."
  [raw-chunks]
  (transduce (comp clean-chunks (map count)) + 0 raw-chunks))

(defn stream-clean-chunks
  "Return a reducible, non-caching `eduction` over raw chunks."
  [raw-chunks]
  (eduction clean-chunks raw-chunks))

;; ============================================================================
;; 9. Concise Extraction and Map Transforms with juxt and reduce-kv
;; ============================================================================

(defn rank-hits
  "Rank search hits by :score descending, then :title ascending."
  [hits]
  (sort-by (juxt (comp - :score) :title) hits))

(defn compact-map
  "Remove entries with nil values from a map without intermediate seqs."
  [m]
  (reduce-kv
    (fn [acc k v]
      (if (some? v) (assoc acc k v) acc))
    {}
    m))

;; ============================================================================
;; Demo entry point
;; ============================================================================

(defn -main
  [& _args]
  (println "=== In Context: Clojure 1.13 & Information-Oriented Idioms ===")
  (println "Inspired by Rich Hickey's Clojure/Conj 2026 keynote 'In Context'")
  (println "Clojure version:" (clojure-version))
  (println)

  (println "1. Fail fast on missing keys (:keys! and :strs!):")
  (println "   call-model valid =>"
           (call-model {:model "gemini-2.5-flash"
                        :prompt "Summarize transducers"
                        :api-key "demo-key"}))
  (println "   call-model missing :api-key =>"
           (try
             (call-model {:model "gemini-2.5-flash" :prompt "Hello"})
             (catch Exception e
               (str "Threw " (.getSimpleName (class e)) ": " (ex-message e)))))
  (println "   parse-json-response =>"
           (parse-json-response {"id" "resp-1" "content" "Clojure values context."}))
  (println)

  (println "2. Collect missing requirements (:missing):")
  (println "   incomplete args =>" (check-tool-args {:query "clojure 1.13"}))
  (println "   complete args   =>" (check-tool-args {:query "clojure 1.13" :limit 5}))
  (println "   nested missing  =>" (check-nested-tool-args {:tool "search" :params {:query "RAG"}}))
  (println)

  (println "3. Prune maps (:select) and apply deep defaults (:all):")
  (println "   prepare-api-body =>"
           (prepare-api-body {:model "gpt-4o"
                              :messages [{:role "user" :content "Hi"}]
                              :internal-trace-id "trace-99"}))
  (println "   normalize-config =>"
           (normalize-config {:timeout-ms 1500
                              :retry-policy {}
                              :custom-header "X-Book-Demo"}))
  (println)

  (println "4. Preserve unknown fields (:excess):")
  (println "   split-llm-response =>"
           (split-llm-response {:id "cmpl-42"
                                :model "gemini-2.5-flash"
                                :usage {:input-tokens 120 :output-tokens 45}
                                :safety-ratings [{:category "HARM" :probability "LOW"}]
                                :system-fingerprint "fp_abc"}))
  (println)

  (println "5. Reusable shapers (clojure.core/selector):")
  (doseq [doc (ingest-raw-docs
                [{:id "d-1" :text "Maps represent information in context." :author "Rich"}
                 {:id "d-2" :source "wiki" :author "Mark"}])]
    (println "  " doc))
  (println)

  (println "6. Namespaced keywords & destructuring:")
  (let [combined (merge-rag-context
                   #:doc{:id "d-1" :text "Clojure is dynamic and information-oriented."}
                   #:search{:id "q-7" :score 0.94}
                   #:llm{:id "resp-3" :summary "Highlights Clojure's dynamic nature."})]
    (println "   format-hit =>" (format-hit combined)))
  (println)

  (println "7. Open polymorphism (defmulti & derive):")
  (println "   ollama =>" (invoke-llm {:provider :provider/ollama :model "llama3.2" :prompt "Hi"}))
  (println "   gemini =>" (invoke-llm {:provider :provider/gemini :model "gemini-2.5-flash" :prompt "Hi"}))
  (println)

  (println "8. Context-independent pipelines (transducers):")
  (let [raw ["  short  " "" "   Clojure transducers decouple transformation from container.   "
             "   Rich Hickey's In Context keynote highlights map destructuring.  "]]
    (println "   ingest-vector     =>" (ingest-vector raw))
    (println "   count-valid-chars =>" (count-valid-chars raw)))
  (println)

  (println "9. Extraction & map transforms (juxt & reduce-kv):")
  (println "   rank-hits   =>"
           (rank-hits [{:title "Bravo" :score 0.85}
                       {:title "Alpha" :score 0.95}
                       {:title "Charlie" :score 0.85}]))
  (println "   compact-map =>"
           (compact-map {:model "gemini" :temperature nil :top-p 0.9 :stop nil})))
