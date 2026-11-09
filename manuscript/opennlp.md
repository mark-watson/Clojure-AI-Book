# Natural Language Processing Using OpenNLP {#opennlp}

Here we use the [Apache OpenNLP project](https://opennlp.apache.org) written in Java. OpenNLP has pre-trained models for tokenization, sentence segmentation, part-of-speech tagging, named entity extraction, chunking, parsing, and coreference resolution. Here we use a subset of OpenNLP's functionality. My Java AI book has a more complete treatment, including building custom classification models and performing chunk-parsing of sentence structure.

Currently, OpenNLP has support for Danish, German, English, Spanish, Portuguese, and Swedish. I include in the github repository pre-trained models for English in the directory **models**.


## Using the Clojure and Java Wrappers for OpenNLP

I won't list the simple Java wrapper code in the directory **src-java** here. You might want to open the files **NLP.java** and **Pair.java** for reference:

{linenos=off}
~~~~~~~~
src-java
└── main
    ├── java
    │   └── com
    │       └── markwatson
    │           └── opennlp
    │               ├── NLP.java
    │               └── Pair.java
    └── resources
        └── log4j.xml
~~~~~~~~


The **project.clj** file shows the setup for incorporating Java code into a Clojure project:

{lang="clojure",linenos=off}
~~~~~~~~
(defproject opennlp-clj "0.1.0-SNAPSHOT"
  :description "Example using OpenNLP with Clojure"
  :url "http://markwatson.com"
  :license
  {:name
   "EPL-2.0 OR GPL-2+ WITH Classpath-exception-2.0"
   :url "https://www.eclipse.org/legal/epl-2.0/"}
  :source-paths      ["src"]
  :java-source-paths ["src-java"]
  :javac-options     ["-target" "17" "-source" "17"]

  :dependencies [[org.clojure/clojure "1.12.6"]
                 ;from my Java AI book:
                 ;[com.markwatson/opennlp "1.0-SNAPSHOT"]
                 [org.apache.opennlp/opennlp-tools "2.5.3"]]
  :repl-options {:init-ns opennlp-clj.core})
  ~~~~~~~~

Note the use of **:java-source-paths** to specify where the Java codes are stored in the project. When you use **lein run** to try the example, both the Java and Clojure code are compiled. When I first wrote this example, I used the maven output target for the OpenNLP example in my Java AI book. I left the dependency in this **project.clj** file commented out and instead added the two Java source files to this project. Copying the code into this project should make it easier for you to run this example.

{width: "80%"}
![Architecture for OpenNLP example](FIG_nlp_opennlp.jpg)

In the following listing, notice that I have two versions of tokenization functions:**tokenize->java** returns Java data structures and**tokenize->seq** returns a Clojure **seq**. The other example wrapper functions take a Java array of tokens as an argument.

{lang="clojure",linenos=on}
~~~~~~~~
(ns opennlp-clj.core
  (:import (com.markwatson.opennlp NLP)))

(defn sentence-splitter
  "tokenize entire sentences"
  [string-input]
  (seq (NLP/sentenceSplitter string-input)))

(defn tokenize->seq
  "tokenize words to Clojure seq"
  [string-input]
  (seq (NLP/tokenize string-input)))

(defn tokenize->java
  "tokenize words to Java array"
  [string-input]
  (NLP/tokenize string-input))

;; Word analysis:

(defn POS
  "part of speech"
  [java-token-array]
  (seq (NLP/POS java-token-array)))

;; Entities:

(defn company-names
  [java-token-array]
  (seq (NLP/companyNames java-token-array)))

(defn location-names
  [java-token-array]
  (seq (NLP/locationNames java-token-array)))

(defn person-names
  [java-token-array]
  (seq (NLP/personNames java-token-array)))
~~~~~~~~

Here I tokenize text into a Java array that is used to call the Java OpenNLP code (in the directory **src-java**). The first operation that you will usually start with for processing natural language text is breaking input text into individual words and sentences.

The test code for this project shows how to use these APIs:

{lang="clojure",linenos=on}
~~~~~~~~
(ns opennlp-clj.core-test
  (:require [clojure.test :as test])
  (:require [opennlp-clj.core :as onlp]))

(def
  test-text
  "The cat chased the mouse around the tree while Mary Smith (who works at IBM in San Francisco) watched.")

(test/deftest pos-test
  (test/testing "parts of speech"
    (let [token-java-array (onlp/tokenize->java test-text)
          token-clojure-seq (onlp/tokenize->seq test-text)
          words-pos (onlp/POS token-java-array)
          companies (onlp/company-names token-java-array)
          places (onlp/location-names token-java-array)
          people (onlp/person-names token-java-array)]
      (println "Input text:
" test-text)
      (println "Tokens as Java array:
" token-java-array)
      (println "Tokens as Clojure seq:
"
               token-clojure-seq)
      (println "Part of speech tokens:
" words-pos)
      (println "Companies:
" companies)
      (println "Places:
" places)
      (println "People:
" people)
      (test/is (= (first words-pos) "DT"))
      (test/is (= companies '("IBM")))
      (test/is (= places '("San Francisco")))
      (test/is (= people '("Mary Smith")))))

  (test/testing "sentence splitting"
    (let [sentences (onlp/sentence-splitter "First sentence. Second sentence.")]
      (test/is (= 2 (count sentences)))
      (test/is (= "First sentence." (first sentences))))))
~~~~~~~~

Here is the test output:

{lang=text,linenos=off}
~~~~~~~~
Input text:
The cat chased the mouse around the tree while Mary Smith (who works at IBM in San Francisco) watched.
Tokens as Java array:
 #object[[Ljava.lang.String; 0x2f04105 [Ljava.lang.String;@2f04105]
Tokens as Clojure seq:
 (The cat chased the mouse around the tree while Mary Smith ( who works at IBM in San Francisco ) watched .)
Part of speech tokens:
 (DT NN VBD DT NN IN DT NN IN NNP NNP -LRB- WP VBZ IN NNP IN NNP NNP -RRB- VBD .)
Companies:
 (IBM)
Places:
 (San Francisco)
People:
 (Mary Smith)
 ~~~~~~~~

The part of speech tokens like DT (determiner), NN (noun), etc. are defined in the README file for this project.

**Note:** My Java AI book covers OpenNLP in more depth, including how to train your own classification models.

We take a different approach to NLP in the next chapter: using the **libpython-clj** library to call Python NLP libraries and pre-trained deep learning models. The Python models have more functionality but the OpenNLP library is much easier to setup and use with Clojure.

## Optional Practice Problems

1. **POS Tag Statistics**: Extend the pipeline in `source-code/nlp_opennlp` to extract and count the occurrences of different POS tags (e.g., nouns vs. verbs) in a given input text.
2. **Custom Regex Tokenizer**: Implement a simple custom tokenizer in Clojure using regular expressions and compare its output directly to the OpenNLP tokenizer results.
3. **Abbreviation Handling**: Write a sentence detector wrapper that handles edge cases like abbreviations (e.g., "Mr.", "Dr.") without incorrectly splitting sentences.
