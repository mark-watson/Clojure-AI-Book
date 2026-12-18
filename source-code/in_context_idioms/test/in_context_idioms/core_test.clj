(ns in-context-idioms.core-test
  (:require [clojure.test :refer [deftest is testing]]
            [in-context-idioms.core :as sut]))

(deftest fail-fast-keys-and-strs-test
  (testing ":keys! succeeds when required keys are present and applies defaults"
    (is (= {:model "gemini-2.5-flash"
            :prompt "Explain transducers"
            :temperature 0.2}
           (sut/call-model {:model "gemini-2.5-flash"
                            :prompt "Explain transducers"
                            :api-key "secret"})))
    (is (= 0.7
           (:temperature (sut/call-model {:model "m"
                                          :prompt "p"
                                          :api-key "k"
                                          :temperature 0.7})))))

  (testing ":keys! throws when a required key or &-checked key is missing"
    (is (thrown? Exception
                 (sut/call-model {:model "m" :prompt "p"})))
    (is (thrown? Exception
                 (sut/call-model {:model "m" :api-key "k"}))))

  (testing ":strs! validates string-keyed JSON maps"
    (is (= {:id "r-1" :content "hello" :finish-reason "stop"}
           (sut/parse-json-response {"id" "r-1" "content" "hello"})))
    (is (thrown? Exception
                 (sut/parse-json-response {"id" "r-1"})))))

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

(deftest select-and-all-test
  (testing ":select prunes internal keys and applies :or defaults"
    (is (= {:model "gpt-4o"
            :messages [{:role "user" :content "Hi"}]
            :temperature 0.0
            :max-tokens 1024}
           (sut/prepare-api-body {:model "gpt-4o"
                                  :messages [{:role "user" :content "Hi"}]
                                  :internal-trace-id "t-1"
                                  :caller "agent"}))))

  (testing ":all preserves extra keys while filling top-level and nested defaults"
    (is (= {:timeout-ms 1500
            :retries 3
            :retry-policy {:backoff-ms 250}
            :custom-flag true}
           (sut/normalize-config {:timeout-ms 1500
                                  :retry-policy {}
                                  :custom-flag true})))))

(deftest excess-fields-test
  (testing ":excess captures provider-specific fields without rejecting them"
    (is (= {:core {:id "id-1" :model "gemini" :usage {:tokens 50}}
            :extra {:safety-ratings [:low] :fingerprint "fp-1"}}
           (sut/split-llm-response {:id "id-1"
                                    :model "gemini"
                                    :usage {:tokens 50}
                                    :safety-ratings [:low]
                                    :fingerprint "fp-1"})))))

(deftest selector-test
  (testing "multi-directive selector returns :select, :excess, and optional :missing"
    (let [[doc1 doc2] (sut/ingest-raw-docs
                        [{:id "d-1" :text "Hello world" :author "Rich"}
                         {:id "d-2" :author "Mark"}])]
      (is (= {:select {:id "d-1" :text "Hello world" :source "unknown"}
              :excess {:author "Rich"}}
             doc1))
      (is (= {:select {:id "d-2" :source "unknown"}
              :missing {:text nil}
              :excess {:author "Mark"}}
             doc2))))

  (testing "single-directive selector returns just the selected map"
    (is (= {:id "d-1" :text "Body" :source "unknown"}
           (sut/select-doc-core {:id "d-1" :text "Body" :extra 123})))))

(deftest namespaced-keywords-test
  (testing "namespaced maps merge without colliding on :id or :text"
    (let [merged (sut/merge-rag-context
                   #:doc{:id "d-1" :text "Clojure is dynamic."}
                   #:search{:id "s-9" :score 0.91}
                   #:llm{:id "l-2" :summary "Dynamic Lisp on the JVM."})]
      (is (= "d-1" (:doc/id merged)))
      (is (= "s-9" (:search/id merged)))
      (is (= {:id "d-1"
              :score 0.91
              :summary "Dynamic Lisp on the JVM."
              :snippet "Clojure is dynamic."}
             (sut/format-hit merged))))))

(deftest multimethod-hierarchy-test
  (testing "defmulti dispatches via derive hierarchy"
    (is (= :localhost
           (:endpoint (sut/invoke-llm {:provider :provider/ollama
                                       :model "llama3.2"
                                       :prompt "Hi"}))))
    (is (= :remote
           (:endpoint (sut/invoke-llm {:provider :provider/gemini
                                       :model "gemini-2.5-flash"
                                       :prompt "Hi"}))))
    (is (= :unknown
           (:endpoint (sut/invoke-llm {:provider :provider/custom
                                       :model "custom-1"}))))))

(deftest transducers-test
  (let [chunks ["  short " "" "   "
                "   This chunk is definitely long enough.  "
                "Another valid chunk for RAG indexing."]]
    (testing "into, transduce, and eduction reuse clean-chunks"
      (is (= ["This chunk is definitely long enough."
              "Another valid chunk for RAG indexing."]
             (sut/ingest-vector chunks)))
      (is (= (+ (count "This chunk is definitely long enough.")
                (count "Another valid chunk for RAG indexing."))
             (sut/count-valid-chars chunks)))
      (is (= (sut/ingest-vector chunks)
             (vec (sut/stream-clean-chunks chunks)))))))

(deftest juxt-and-reduce-kv-test
  (testing "rank-hits sorts by score descending then title ascending"
    (is (= [{:title "Alpha" :score 0.95}
            {:title "Bravo" :score 0.85}
            {:title "Charlie" :score 0.85}]
           (sut/rank-hits [{:title "Charlie" :score 0.85}
                           {:title "Bravo" :score 0.85}
                           {:title "Alpha" :score 0.95}]))))

  (testing "compact-map drops nil values while keeping false"
    (is (= {:model "gemini" :stream false :top-p 0.9}
           (sut/compact-map {:model "gemini"
                             :temperature nil
                             :stream false
                             :top-p 0.9
                             :stop nil})))))
