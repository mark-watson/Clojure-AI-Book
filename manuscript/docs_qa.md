# Question Answering Using OpenAI APIs and a Local Embeddings Vector Database

The examples in this chapter are inspired by the Python LangChain and LlamaIndex projects, with just the parts I need for my projects written from scratch in Clojure. I wrote a Python book “LangChain and LlamaIndex Projects Lab Book: Hooking Large Language Models Up to the Real World Using GPT-3, ChatGPT, and Hugging Face Models in Applications” in March 2023: [https://leanpub.com/langchain](https://leanpub.com/langchain) that you might also be interested in.

The GitHub repository for this example can be found here: [https://github.com/mark-watson/Clojure-AI-Book-Code/tree/main/docs_qa](https://github.com/mark-watson/Clojure-AI-Book-Code/tree/main/docs_qa). We will be using an OpenAI API wrapper from the last chapter that you should have installed with **lein install** on your local system.

We use two models in this example: the vector embedding model **text-embedding-3-small**
and a text completion model.
The embedding model generates a vector for each "chunk" of the input documents. We break documents into chunks of whole sentences, up to about 600 characters each, and calculate an embedding vector for each chunk. A dot product between two embedding vectors tells us how close in meaning two chunks of text are. We also calculate embedding vectors for user queries and use them to find the chunks most likely to help answer the query. We join the best chunks into a prompt for a GPT text completion model (we use the gpt-5.4-nano model).


## Implementing a Local Vector Database for Document Embeddings

The function **build-index** reads all **.txt** and **.md** files in the **data** directory, breaks each document into chunks, and calls the OpenAI embeddings API for each chunk. It returns a vector of maps, each holding a chunk's **:text** and **:embedding**. This vector is our in-memory vector database. Nothing happens when the namespace loads: the program builds the index when **-main** calls **build-index**, so the code also works when compiled into an uberjar.

Embedding API calls cost money and take time, so **build-index** caches embeddings in the file **embeddings-cache.edn**. The cache maps chunk text to its embedding vector and records the embedding model name. On later runs, only new or changed chunks go to the API. If you switch embedding models, the code discards the cache because vectors from different models are not comparable.

To answer a query, we calculate an embedding vector for the query, score every chunk with a dot product, and keep the five best chunks (the "top k"). We also drop chunks that score below a low threshold. Taking the top k instead of every chunk above a fixed threshold keeps the prompt a predictable size: a fixed threshold can select the whole corpus for one query and nothing for the next. We then combine the text of the best chunks with the user's query and send it to an OpenAI API for text completion.


{width: "80%"}
![Architecture for document QA example](FIG_docs_qa.jpg)



## Create Local Embeddings Vectors From Local Text Files with OpenAI GPT APIs

The code for handling OpenAI API calls is in the library **openai_api** in the GitHub repository for this book. If you use Leiningen, install that example project locally using:

    lein install

The **deps.edn** file instead refers to the library with `{:local/root "../openai_api"}`, so no install step is needed with the Clojure CLI.

The function **break-into-chunks** splits text into sentences and packs whole sentences into each chunk. Chunks overlap by one sentence, so a fact that spans a chunk boundary still appears whole in one chunk. Splitting on sentences instead of every 200 characters keeps words and sentences intact, which gives better embeddings. A single sentence longer than the size limit becomes its own chunk.

The code using text embeddings is located in **src/docs_qa/vectordb.clj**:

```clojure
(ns docs-qa.vectordb
  "A tiny in-memory vector store: load text files, split them into
   sentence-aligned chunks, embed each chunk with OpenAI, and cache the
   embeddings on disk so they are only computed once per chunk."
  (:require [clojure.java.io :as io]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [openai-api.core :as openai]))

(def default-data-dir "data")
(def default-cache-file "embeddings-cache.edn")

(def max-chunk-chars
  "Chunks are built from whole sentences up to roughly this many characters."
  600)

(def min-chunk-chars
  "Chunks shorter than this carry too little context to be worth embedding."
  40)

;;; ── Loading and chunking ───────────────────────────────────────────────────

(defn document-texts-from-dir
  "Return the contents of every .txt or .md file directly inside DIR-PATH,
   sorted by file name."
  [dir-path]
  (->> (.listFiles (io/file dir-path))
       (filter #(and (.isFile ^java.io.File %)
                     (re-find #"(?i)\.(txt|md)$" (.getName ^java.io.File %))))
       (sort-by #(.getName ^java.io.File %))
       (mapv slurp)))

(defn split-sentences
  "Split TEXT into sentences on ., ! or ? followed by whitespace."
  [text]
  (->> (str/split (str/trim (str/replace text #"\s+" " ")) #"(?<=[.!?])\s+")
       (remove str/blank?)))

(defn break-into-chunks
  "Group whole sentences from TEXT into chunks of at most MAX-CHARS characters
   (a single longer sentence becomes its own chunk). Consecutive chunks
   overlap by one sentence so that context spanning a chunk boundary is not
   lost."
  ([text] (break-into-chunks text max-chunk-chars))
  ([text max-chars]
   (loop [sentences (split-sentences text)
          current   []
          chunks    []]
     (if-let [s (first sentences)]
       (let [fits? #(<= (count (str/join " " %)) max-chars)
             candidate (conj current s)]
         (if (or (empty? current) (fits? candidate))
           (recur (rest sentences) candidate chunks)
           ;; close this chunk and start a new one that overlaps by the last
           ;; sentence -- but only when that overlap leaves room for S, so
           ;; every iteration makes progress.
           (let [overlap [(peek current)]]
             (recur sentences
                    (if (fits? (conj overlap s)) overlap [])
                    (conj chunks (str/join " " current))))))
       (cond-> chunks
         (seq current) (conj (str/join " " current)))))))

(defn document-texts-to-chunks [strings]
  (->> strings
       (mapcat break-into-chunks)
       (filter #(> (count %) min-chunk-chars))
       vec))

;;; ── Embedding cache ────────────────────────────────────────────────────────

(defn- read-cache [cache-file]
  (let [f (io/file cache-file)]
    (if (.exists f)
      (let [{:keys [model entries]} (edn/read-string (slurp f))]
        ;; embeddings from a different model are not comparable: discard them
        (if (= model openai/embedding-model) entries {}))
      {})))

(defn- write-cache [cache-file entries]
  (spit cache-file (pr-str {:model openai/embedding-model :entries entries})))

(defn build-index
  "Return a vector of {:text chunk :embedding [...]} for every chunk of the
   documents in DATA-DIR. Embeddings are read from CACHE-FILE when present;
   only new or changed chunks are sent to the OpenAI embeddings API, and the
   cache is rewritten when anything new was computed."
  ([] (build-index default-data-dir default-cache-file))
  ([data-dir cache-file]
   (let [chunks  (document-texts-to-chunks (document-texts-from-dir data-dir))
         cached  (read-cache cache-file)
         missing (remove #(contains? cached %) chunks)
         fresh   (into {} (map (fn [c] [c (vec (openai/embeddings c))])) missing)
         entries (merge (select-keys cached chunks) fresh)]
     (when (seq fresh)
       (write-cache cache-file entries))
     (mapv (fn [c] {:text c :embedding (entries c)}) chunks))))
```

Each element of the index returned by **build-index** is a map holding a chunk and its embedding vector of 1536 floating point numbers. Here is the first element, with the vector shortened:

```
{:text "Amyl alcohol is an organic compound with the formula C 5 H 12 O. All eight isomers of amyl alcohol are known. The most important is isobutyl carbinol, this being the chief constituent of fermentation amyl alcohol, and consequently a constituent of fusel oil. It can be separated from fusel oil by shaking with strong brine , separating the oily layer from the brine layer and it, the portion boiling between 125 and 140 C. being collected."
 :embedding [...]}
```


## Using Local Embeddings Vector Database with OpenAI GPT APIs

The main application code is in the file **src/docs_qa/core.clj**. The function **best-vector-matches** takes the index built by **build-index**, scores each chunk against the query, and returns the text of the best **top-k** chunks, highest score first. The function **make-prompt** tells the model to answer only from the context and to say so when the context lacks the answer, which reduces made-up answers:

```clojure
(ns docs-qa.core
  (:require [clojure.string :as str]
            [openai-api.core :as openai]
            [docs-qa.vectordb :as vectordb])
  (:gen-class))

(def default-top-k
  "Number of best-matching chunks to put in the prompt context."
  5)

(def min-score
  "Chunks scoring below this similarity are never used, even if they are in
   the top k. text-embedding-3-small scores for related text are typically
   well above this value."
  0.2)

(defn best-vector-matches
  "Return the text of the TOP-K chunks in INDEX most similar to QUERY
   (highest score first), joined into a single context string."
  ([index query] (best-vector-matches index query default-top-k))
  ([index query top-k]
   (let [query-embedding (openai/embeddings query)]
     (->> index
          (map (fn [{:keys [text embedding]}]
                 {:text text :score (openai/dot-product query-embedding embedding)}))
          (filter #(>= (:score %) min-score))
          (sort-by :score >)
          (take top-k)
          (map :text)
          (str/join "\n\n")))))

(defn make-prompt [context question]
  (str "Answer the QUESTION using only the following CONTEXT. "
       "If the CONTEXT does not contain the answer, say so.\n\n"
       "CONTEXT:\n" context "\n\nQUESTION: " question))

(defn answer-prompt [prompt]
  (openai/completions prompt))

(defn -main
  []
  (println "Loading text files in ./data/, chunking, and getting OpenAI embeddings (cached in"
           vectordb/default-cache-file ")...")
  (let [index (vectordb/build-index)]
    (println "...done:" (count index) "chunks indexed.")
    (loop []
      (println "Enter a query (empty line to quit):")
      (let [input (read-line)]
        (if (str/blank? input)
          (do
            (println "Done.")
            (shutdown-agents))
          (let [prompt (make-prompt (best-vector-matches index input) input)]
            (println "** PROMPT:" prompt)
            (println (answer-prompt prompt))
            (recur)))))))
```

The main function builds the index from the text files in **./data/**, using cached embeddings when it can. It then loops, reading questions about your local documents. For each question it finds the most relevant chunks, builds a prompt from them and your question, and prints the prompt and the answer. Enter an empty line or control-D to stop the program:

```Console
$ lein run
Loading text files in ./data/, performing chunking and getting OpenAI embeddings...
...done loading data and getting local embeddings.
Enter a query:
What is Chemistry. How useful, really, are the sciences. Is Amyl alcohol is an organic compound?
PROMPT: With the following CONTEXT: Amyl alcohol is an organic compound with the formula C 5 H 12 O. All eight isomers of amyl alcohol are known. The most important is isobutyl carbinol, this being the chief constituent of fermentation .een 128 and 132 C only being collected. The 1730 definition of the word "chemistry", as used by Georg Ernst Stahl, meant the art of resolving mixed, compound, or aggregate bodies into their principles .; and of composing such bodies from those principles. In 1837, Jean-Baptiste Dumas considered the word "chemistry" to refer to the science concerned with the laws and effects of molecular forces.[16] .This definition further evolved until, in 1947, it came to mean the science of substances: their structure, their properties, and the reactions that change them into other substances - a characterizat .ion accepted by Linus Pauling.[17] More recently, in 1998, the definition of "chemistry" was broadened to mean the study of matter and the changes it undergoes, as phrased by Professor Raymond Chang. .ther aggregates of matter. This matter can be studied in solid, liquid, or gas states, in isolation or in combination. The interactions, reactions and transformations that are studied in chemistry are ANSWER: What is Chemistry. How useful, really, are the sciences. Is Amyl alcohol is an organic compound?

Chemistry is the science of substances: their structure, their properties, and the reactions that change them into other substances. Amyl alcohol is an organic compound with the formula C5H12O. All eight isomers of amyl alcohol
Enter a query:
What is the Austrian School of Economics?
PROMPT: With the following CONTEXT: The Austrian School (also known as the Vienna School or the Psychological School ) is a Schools of economic thought|school of economic thought that emphasizes the spontaneous organizing power of the p .rice mechanism. Austrians hold that the complexity of subjective human choices makes mathematical modelling of the evolving market extremely difficult (or Undecidable and advocate a "laissez faire" ap .proach to the economy. Austrian School economists advocate the strict enforcement of voluntary contractual agreements between economic agents, and hold that commercial transactions should be subject t .o the smallest possible imposition of forces they consider to be (in particular the smallest possible amount of government intervention). The Austrian School derives its name from its predominantly Au .strian founders and early supporters, including Carl Menger, Eugen von Böhm-Bawerk and Ludwig von Mises. Economics is the social science that analyzes the production, distribution, and consumption of .growth, and monetary and fiscal policy. The professionalization of economics, reflected in the growth of graduate programs on the subject, has been described as "the main change in economics since .essional study; see Master of Economics. Economics is the social science that studies the behavior of individuals, households, and organizations (called economic actors, players, or agents), whe . govern the production, distribution and consumption of goods and services in an exchange economy.[3] An approach to understanding these processes, through the study of agent behavior under scarcity, ANSWER: What is the Austrian School of Economics?


The Austrian School of Economics is a school of economic thought that emphasizes the spontaneous organizing power of the price mechanism and advocates a "laissez faire" approach to the economy. It is named after its predominantly Austrian founders and early supporters, including
Enter a query:
Done.
```

## Wrap Up for Using Local Embeddings Vector Database to Enhance the Use of GPT-5-nano APIs with Local Documents

As I write this in May 2023, I have been working almost exclusively with OpenAI APIs for the last year and using the Python libraries for LangChain and LlamaIndex for the last three months.

I started writing the examples in this chapter for my own use, implementing a tiny subset of the LangChain and LlamaIndex libraries in Clojure for creating local embedding vector data stores and for interactive chat using my own data.

## Optional Practice Problems

1. **PDF Parsing Support**: Extend the document Q&A project in `source-code/docs_qa` to parse and extract text from PDF files in addition to plain text files.
2. **Chunking Tuning**: Change **max-chunk-chars**, the one-sentence overlap, and **default-top-k**, and analyze their effect on retrieval accuracy.
3. **Result Reranking**: Integrate a reranking step on retrieved document chunks before formatting them for the LLM context.
