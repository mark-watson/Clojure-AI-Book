# Information in Context: Clojure 1.13 Idioms for AI Code

This chapter owes its ideas to Rich Hickey. His Clojure/Conj 2026 keynote, *In Context*, argues that programs should treat information as plain maps and take that information apart where they use it, rather than lock it inside rigid types. Clojure 1.13 adds new map destructuring directives and a `selector` macro that put this idea into the core language. I took notes while watching the talk, wrote down short ideas for how they apply to the AI examples in this book, and then wrote the example code for this chapter from those notes. Any errors in how I apply his ideas are mine.

The code for this chapter is in the directory **Clojure-AI-Book-Code/in_context_idioms**, also at [https://github.com/mark-watson/Clojure-AI-Book-Code/tree/main/in_context_idioms](https://github.com/mark-watson/Clojure-AI-Book-Code/tree/main/in_context_idioms).

{width: "80%"}
![Architecture for In Context idioms example](FIG_in_context_idioms.jpg)

## Why Information Needs Context

Most of the code in this book sits at a boundary. We send JSON to OpenAI, Gemini, or Ollama, and JSON comes back. An agent receives tool arguments that an LLM wrote. A RAG system reads document chunks from files and web pages. In each case a map arrives from a system we do not control, and our code must answer three questions:

1. Does the map hold every key I need?
2. Which keys do I care about, and what defaults fill the gaps?
3. What extra keys came along, and what should I do with them?

Static type systems answer these questions with a class per message shape. That approach breaks often in LLM work because providers add fields every few months, and a model may omit an argument or invent a new one. Hickey's point is that the *context* of use, not a global schema, should decide which keys matter. A function that builds an API request cares about four keys. A logging function cares about all of them. Both read the same map.

Before Clojure 1.13 we answered these questions with `:keys` destructuring plus hand-written `assert`, `select-keys`, `merge`, and `dissoc` calls. Clojure 1.13 moves the answers into the destructuring form itself:

| Directive | Question it answers |
|-----------|---------------------|
| `:keys!`, `:strs!`, `:syms!` | Which keys must be present? (throws if absent) |
| `&` inside `:keys!` | Which keys must be present but need no local name? |
| `:missing` | Which required keys are absent? (collects instead of throwing) |
| `:select` | What map holds only the keys I named, plus defaults? |
| `:all` | What map holds every input key, plus defaults? |
| `:excess` | Which input keys did I not name? |
| `selector` | Can I turn a destructuring form into a reusable function? |

All of these work through nested maps. The rest of the chapter also covers four idioms that work in any recent Clojure release and fit the same style: namespaced keywords, multimethods with `derive`, transducers, and `juxt` with `reduce-kv`. The book's other examples do not use these idioms, so this chapter fills that gap.

## Project Setup

Clojure 1.13 is in alpha as I write this chapter, so the project pins a specific build. Clojure 1.13 needs Java 17 or later. Here is the file **deps.edn**:

```clojure
{:paths ["src" "test"]
 :deps {org.clojure/clojure {:mvn/version "1.13.0-alpha12"}}
 :aliases
 {:run {:main-opts ["-m" "in-context-idioms.core"]}}}
```

The file **project.clj** holds the same dependency for Leiningen users:

```clojure
(defproject in-context-idioms "0.1.0-SNAPSHOT"
  :description "Clojure 1.13 map destructuring, selector, and information-oriented idioms inspired by Rich Hickey's 'In Context' keynote"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.13.0-alpha12"]]
  :repl-options {:init-ns in-context-idioms.core}
  :main in-context-idioms.core)
```

The project has no other dependencies and makes no network calls. Every example uses sample maps shaped like real LLM requests and responses, so you can run it without API keys.

## Sample Data

The functions in this chapter take maps like the ones our LLM wrappers in earlier chapters build and parse. Here is a request map that a caller might pass to an LLM client:

```clojure
{:model "gemini-2.5-flash"
 :prompt "Summarize transducers"
 :api-key "demo-key"}
```

Here is a response map after JSON decoding with keyword keys. Note the provider-specific fields `:safety-ratings` and `:system-fingerprint` that our code does not need:

```clojure
{:id "cmpl-42"
 :model "gemini-2.5-flash"
 :usage {:input-tokens 120 :output-tokens 45}
 :safety-ratings [{:category "HARM" :probability "LOW"}]
 :system-fingerprint "fp_abc"}
```

Here are raw RAG documents. The second one lacks the `:text` key, which a real ingestion pipeline sees when a scraper fails:

```clojure
[{:id "d-1" :text "Maps represent information in context." :author "Rich"}
 {:id "d-2" :source "wiki" :author "Mark"}]
```

Now we walk through the file **src/in_context_idioms/core.clj** one section at a time. Taken together, the listings below make up the complete file.

## The Namespace

```clojure
(ns in-context-idioms.core
  "Clojure 1.13 map destructuring, selector, and information-oriented idioms
   applied to practical AI/LLM/RAG tasks.

   Inspired by Rich Hickey's Clojure/Conj 2026 keynote, 'In Context',
   and the notes in Rich.md."
  (:require [clojure.string :as str])
  (:gen-class))
```

We need only `clojure.string`. The `selector` macro lives in `clojure.core`, so no extra require is needed for it.

## Idiom 1: Fail Fast with :keys! and :strs!

Plain `:keys` binds a missing key to `nil`. That `nil` then flows deep into the program and fails far from its cause, often as an HTTP 400 error from an LLM provider. The new `:keys!` directive throws at the function boundary when a key is absent.

In `call-model` below, `model` and `prompt` must exist. The `& :api-key` part says that `:api-key` must also exist, but the function body does not need a local named `api-key`. This documents and checks the requirement without an unused binding. The optional `:temperature` key still uses plain `:keys` with an `:or` default.

JSON parsers often return string keys. The `:strs!` directive does the same check for those maps, as `parse-json-response` shows.

```clojure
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
```

When a required key is absent, Clojure throws an `IllegalArgumentException` with a message such as `Missing required key: :api-key`. We will see that message in the program output later.

## Idiom 2: Collect Missing Keys with :missing

Throwing is right for a programmer error, but wrong for an agent that asks an LLM to call a tool. LLMs omit arguments. A better response is to tell the model which arguments it left out so it can try again. Adding the `:missing` directive changes `:keys!` so it collects absent keys into a map instead of throwing.

```clojure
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
```

The missing map has each absent key mapped to `nil`, for example `{:limit nil}`. When every key is present, `missing-keys` is empty and `seq` returns `nil`.

Tool arguments often nest. Here a `:params` map must hold `:query` and `:top-k`. The `:missing` directive at the top level also gathers keys missing from the nested form, and keeps the nesting in its result:

```clojure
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
```

If `:top-k` is absent, the result is `{:params {:top-k nil}}`. An agent can serialize that map straight into its retry message to the model.

## Idiom 3: Prune with :select, Fill with :all

Our programs carry extra keys in their maps: trace IDs, caller names, cache flags. Some LLM APIs reject unknown fields, so we must strip these before we send a request. The usual fix is `select-keys` plus a `merge` of defaults, which repeats the key list twice. The `:select` directive builds that map from the destructuring form itself: only the named keys, with `:or` defaults filled in.

```clojure
(defn prepare-api-body
  "Strip internal metadata before sending a payload to a strict REST API.
   :select builds a map containing only the named keys plus :or defaults."
  [{:keys [model messages temperature & :max-tokens]
    :or {temperature 0.0 :max-tokens 1024}
    :select api-payload}]
  api-payload)
```

The `& :max-tokens` form names a key for `:select` and `:or` without binding a local. The body is a single symbol because the destructuring form does all the work.

The `:all` directive does the opposite job. It keeps every input key and fills in defaults, including defaults in nested maps. This suits configuration, where callers may pass keys that downstream code needs but this function does not know about:

```clojure
(defn normalize-config
  "Fill in defaults (including nested defaults) while keeping all caller-supplied
   extra keys using :all."
  [{:keys [timeout-ms retries]
    {:keys [backoff-ms]
     :or {backoff-ms 250}} :retry-policy
    :or {timeout-ms 5000 retries 3}
    :all full-config}]
  full-config)
```

Given `{:timeout-ms 1500 :retry-policy {} :custom-header "X-Book-Demo"}`, the result keeps `:custom-header`, adds `:retries 3`, and fills `:backoff-ms 250` inside `:retry-policy`. Doing that deep merge by hand takes several lines of `update` and `merge`.

## Idiom 4: Keep Unknown Fields with :excess

Provider responses grow new fields often. A strict parser that rejects them breaks when a provider ships an update. A loose parser that ignores them throws away data we might want for logs or audits. The `:excess` directive gives us both halves: `:select` holds the keys we named, and `:excess` holds the rest.

```clojure
(defn split-llm-response
  "Separate known response fields from provider-specific metadata so extra
   fields can be logged, audited, or forwarded without rejecting the payload."
  [{:keys! [id model]
    :keys [usage]
    :select core-data
    :excess extra-data}]
  {:core core-data
   :extra extra-data})
```

This function also requires `:id` and `:model` with `:keys!`, so one destructuring form validates, prunes, and splits the response.

## Idiom 5: Reusable Shapers with selector

The directives above live inside a function's parameter list. Often we want the same shape as a value we can pass to `map` or use in a transducer. The `selector` macro compiles a map destructuring form into a function. Its docstring states the rule for its return value: with one directive, the function returns that directive's value; with more than one, it returns a map keyed by directive. The names bound in the form (`doc`, `missing`, `extra` below) are ignored because `selector` makes no local bindings.

```clojure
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
```

Because `normalize-doc` includes `:missing`, it does not throw when a document lacks `:text`. The `:missing` key appears in its result only when something is absent. A RAG pipeline can split good and bad documents with `(group-by #(contains? % :missing) ...)`.

## Idiom 6: Namespaced Keywords

The next four idioms work in Clojure 1.12 as well. When we merge facts from many contexts into one map, plain keys collide. A RAG result has a document `:id`, a search hit `:id`, and an LLM response `:id`. If we `merge` them, the last one wins and we lose data. Hickey has long urged namespaced keywords for this reason: `:doc/id`, `:search/id`, and `:llm/id` can sit side by side in a flat map. Namespaced destructuring with `:doc/keys` keeps the local names short.

```clojure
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
```

The caller builds the input maps with namespaced map literals such as `#:doc{:id "d-1" :text "..."}`, which expand to `{:doc/id "d-1" :doc/text "..."}`.

## Idiom 7: Open Dispatch with defmulti and derive

Several chapters in this book wrap a single LLM provider. A program that supports many providers often grows a `case` or `cond` on the provider name, and each new provider means editing that function. A multimethod dispatches on any function of its arguments, and `derive` builds a hierarchy of keywords with no Java classes involved. New providers join by deriving from a parent, or by adding their own `defmethod` in another namespace.

```clojure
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
```

The dispatch function is the keyword `:provider`, so the request map itself picks the method. A call with `:provider/gemini` finds no exact method, walks up the hierarchy to `:provider/cloud`, and uses that method. In a real program these methods would call the wrapper libraries from the OpenAI, Gemini, and Ollama chapters; here they return a description of the call so the example stays offline.

## Idiom 8: Transducers

Hickey introduced transducers to separate a transformation from the collection it runs over. A RAG ingestion step trims chunks, drops blanks, and drops short fragments. We may want the result as a vector, as a count, or as a lazy stream fed to an embedding API. With transducers we write the steps once and reuse them in each context:

```clojure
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
```

Note that `comp` with transducers runs left to right: trim first, then remove blanks, then filter by length. In `count-valid-chars` we add one more step, `(map count)`, and `transduce` sums the lengths with `+` and no intermediate sequence. The `eduction` call returns a recipe that runs each time something reduces over it, which suits large inputs we do not want cached.

## Idiom 9: juxt and reduce-kv

Search results often need a sort on more than one key. The function `juxt` takes several functions and returns a function that returns a vector of their results. Clojure compares vectors element by element, so `(juxt (comp - :score) :title)` sorts by score descending, then breaks ties by title ascending.

Optional API parameters often arrive as `nil`. Many APIs treat a JSON `null` as an error, so we drop those entries. The function `reduce-kv` walks a map's entries without making a sequence of pairs first:

```clojure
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
```

We test with `some?` rather than truthiness so that a `false` value, such as `:stream false`, survives.

## The Demo Entry Point

The last part of the file is `-main`, which runs each idiom on the sample data and prints the result:

```clojure
(defn -main
  [& _args]
  (println "=== In Context: Clojure 1.13 & Information-Oriented Idioms ===")
  (println "Inspired by Rich Hickey's Clojure/Conj 2026 keynote 'In Context' and Rich.md")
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
```

## Running the Example

Run the demo with the Clojure CLI from the **in_context_idioms** directory:

{linenos=off}
~~~~~~~~
$ clojure -M:run
=== In Context: Clojure 1.13 & Information-Oriented Idioms ===
Inspired by Rich Hickey's Clojure/Conj 2026 keynote 'In Context' and Rich.md
Clojure version: 1.13.0-alpha12

1. Fail fast on missing keys (:keys! and :strs!):
   call-model valid => {:model gemini-2.5-flash, :prompt Summarize transducers, :temperature 0.2}
   call-model missing :api-key => Threw IllegalArgumentException: Missing required key: :api-key
   parse-json-response => {:id resp-1, :content Clojure values context., :finish-reason stop}

2. Collect missing requirements (:missing):
   incomplete args => {:status :retry, :missing {:limit nil}}
   complete args   => {:status :ok, :query clojure 1.13, :limit 5}
   nested missing  => {:status :retry, :missing {:params {:top-k nil}}}

3. Prune maps (:select) and apply deep defaults (:all):
   prepare-api-body => {:messages [{:role user, :content Hi}], :max-tokens 1024, :temperature 0.0, :model gpt-4o}
   normalize-config => {:timeout-ms 1500, :retries 3, :retry-policy {:backoff-ms 250}, :custom-header X-Book-Demo}

4. Preserve unknown fields (:excess):
   split-llm-response => {:core {:usage {:input-tokens 120, :output-tokens 45}, :id cmpl-42, :model gemini-2.5-flash}, :extra {:safety-ratings [{:category HARM, :probability LOW}], :system-fingerprint fp_abc}}

5. Reusable shapers (clojure.core/selector):
   {:select {:source unknown, :id d-1, :text Maps represent information in context.}, :excess {:author Rich}}
   {:select {:source wiki, :id d-2}, :excess {:author Mark}, :missing {:text nil}}

6. Namespaced keywords & destructuring:
   format-hit => {:id d-1, :score 0.94, :summary Highlights Clojure's dynamic nature., :snippet Clojure is dynamic and information-orien}

7. Open polymorphism (defmulti & derive):
   ollama => {:endpoint :localhost, :provider :provider/ollama, :model llama3.2, :prompt Hi}
   gemini => {:endpoint :remote, :provider :provider/gemini, :model gemini-2.5-flash, :prompt Hi}

8. Context-independent pipelines (transducers):
   ingest-vector     => [Clojure transducers decouple transformation from container. Rich Hickey's In Context keynote highlights map destructuring.]
   count-valid-chars => 121

9. Extraction & map transforms (juxt & reduce-kv):
   rank-hits   => ({:title Alpha, :score 0.95} {:title Bravo, :score 0.85} {:title Charlie, :score 0.85})
   compact-map => {:model gemini, :top-p 0.9}
~~~~~~~~

Leiningen users can run `lein run` instead. Strings print without quotes because `println` uses `str`, not `pr-str`.

## Interpreting the Results

Each section of the output answers one of the three boundary questions from the start of the chapter.

**Which keys must be present?** Section 1 shows the valid call returning a map with the default temperature of 0.2, and the call without `:api-key` throwing at once with a message that names the absent key. Note that `:api-key` does not appear in the result map: the `&` form checked it but bound nothing, so the function could not leak it by accident. In section 2 the same requirement produces data instead of an exception. The nested case returns `{:params {:top-k nil}}`, which tells an LLM both which argument it missed and where it belongs.

**Which keys do I care about, and what defaults apply?** In section 3, `prepare-api-body` dropped `:internal-trace-id` and added `:max-tokens 1024` and `:temperature 0.0`. Key order in the printed map differs from the input order because Clojure maps are unordered; JSON encoders do not care. The `normalize-config` result shows `:all` at work: the caller's `:custom-header` survived, `:retries 3` appeared, and the empty `:retry-policy` map gained `:backoff-ms 250`.

**What extra keys came along?** Section 4 split the response into the three fields we use and the two provider fields we do not. Section 5 shows the same split from a reusable `selector`. The first document has no `:missing` key at all. The second has `{:text nil}` under `:missing`, while its `:source "wiki"` beat the default, so a pipeline can route it to a retry queue with no `try` or `catch`.

The remaining sections show the supporting idioms. In section 6 the merged map held three different `:id` values and `format-hit` picked the document's one. In section 7, Ollama dispatched to the local method and Gemini to the cloud method through the `derive` hierarchy. In section 8 the `"short"` chunk (5 characters after trimming) and the blank string fell out; the two long chunks have 59 and 62 characters after trimming, which sum to the 121 that `transduce` reported. In section 9 Bravo and Charlie tied at 0.85 and `juxt` ordered them by title, and `compact-map` removed both `nil` entries.

## Testing

The file **test/in_context_idioms/core_test.clj** holds nine tests, one per idiom. Here are the tests for `:missing`, which check both the flat and nested cases:

```clojure
(deftest missing-requirements-test
  (testing ":missing collects absent required keys instead of throwing"
    (is (= {:status :retry
            :missing {:limit nil}}
           (sut/check-tool-args {:query "clojure"})))
    (is (= {:status :ok
            :query "clojure"
            :limit 10}
           (sut/check-tool-args {:query "clojure" :limit 10}))))

  (testing ":missing collects nested absent required keys"
    (is (= {:status :retry
            :missing {:params {:top-k nil}}}
           (sut/check-nested-tool-args {:tool "vector-search"
                                        :params {:query "RAG"}})))
    (is (= {:status :ok
            :tool "vector-search"
            :query "RAG"
            :top-k 5}
           (sut/check-nested-tool-args {:tool "vector-search"
                                        :params {:query "RAG" :top-k 5}})))))
```

Run the suite with the shared test runner used by the other offline examples:

{linenos=off}
~~~~~~~~
$ clojure -M ../run_tests.clj

Testing in-context-idioms.core-test

Ran 9 tests containing 27 assertions.
0 failures, 0 errors.
~~~~~~~~

The project is also part of `make test` in the **source-code** directory.

## Wrap Up

Rich Hickey's *In Context* keynote frames a simple idea: information is a map, and each function should take from it what it needs, in its own context. Clojure 1.13 turns that idea into syntax. With `:keys!` and `:missing` a function states which keys it requires and chooses between throwing and reporting. With `:select`, `:all`, and `:excess` it decides what to keep, what to fill in, and what to set aside. With `selector` the same shape becomes a function we can pass around.

These tools fit AI work well because LLM inputs and outputs are loose by nature. Models omit arguments, providers add fields, and documents arrive half-parsed. The idioms in this chapter let us handle each case at the boundary in a line or two, without a schema library. Namespaced keywords, multimethods, transducers, `juxt`, and `reduce-kv` round out the style and work in any recent Clojure.

I thank Rich Hickey for the keynote that prompted this chapter and for Clojure itself.

## Practice Problems

1. **Retry loop for tool calls.** Write a function `run-tool-with-retry` that takes a tool function, an argument map, and a function `ask-llm` that receives a `:missing` map and returns a new argument map. Use `check-nested-tool-args` to validate, and stop after three attempts. Test it with a fake `ask-llm` that fills in one missing key per call.

2. **String-keyed responses with :excess.** The OpenAI chapter's wrapper decodes JSON with string keys. Write `split-openai-response` that uses `:strs!` to require `"id"` and `"choices"`, binds `"usage"` with `:strs`, and returns `{:core ... :extra ...}` using `:select` and `:excess`. Check that the `:select` map keeps string keys.

3. **Selector in a transducer.** Build a transducer `docs-xf` that applies `normalize-doc` with `map`, keeps only results that lack a `:missing` key, and then extracts the `:select` map. Use it with `into []` and with `transduce` to count characters across all `:text` values.

4. **A new provider.** Add `:provider/moonshot` to the hierarchy as a cloud provider without editing any existing `defmethod`. Then add `:provider/llamacpp` as a local provider that needs a `:port` key, and give it its own method that uses `:keys!` to require `:port`. Confirm that `:provider/ollama` still dispatches to the shared local method.

5. **Deep compaction.** Extend `compact-map` so it also removes `nil` values inside nested maps and drops nested maps that become empty. Keep `false` values. Write tests for a map nested three levels deep.

6. **Config audit.** Write `audit-config` with a single destructuring form that uses `:all` and `:excess` together on the config shape from `normalize-config`. Return the full config with defaults applied and a list of keys the function did not recognize, so a caller can log unknown settings.
