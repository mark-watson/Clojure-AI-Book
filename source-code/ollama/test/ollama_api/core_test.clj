(ns ollama-api.core-test
  (:require [clojure.test :refer :all]
            [clojure.data.json]
            [ollama-api.core :as ollama]))

(def some-text
  "Jupiter is the fifth planet from the Sun and the largest in the Solar System. It is a gas giant with a mass one-thousandth that of the Sun, but two-and-a-half times that of all the other planets in the Solar System combined. Jupiter is one of the brightest objects visible to the naked eye in the night sky, and has been known to ancient civilizations since before recorded history. It is named after the Roman god Jupiter.[19] When viewed from Earth, Jupiter can be bright enough for its reflected light to cast visible shadows,[20] and is on average the third-brightest natural object in the night sky after the Moon and Venus.")

(deftest completions-test
  (testing "ollama completions API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked completions result\"}"})]
      (let [results (ollama/completions "He walked to the river")]
        (println results)
        (is (string? results))
        (is (= "Mocked completions result" results))))))

(deftest summarize-test
  (testing "ollama summarize API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked summary\"}"})]
      (let [results (ollama/summarize some-text)]
        (println results)
        (is (string? results))
        (is (= "Mocked summary" results))))))

(deftest question-answering-test
  (testing "ollama question-answering API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked answer\"}"})]
      (let [results (ollama/answer-question "Where is the Valley of Kings?")]
        (println results)
        (is (string? results))
        (is (= "Mocked answer" results))))))

(deftest chat-test
  (testing "ollama chat API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"message\": {\"content\": \"Mocked chat response\"}}}"})]
      (let [messages [{:role "user" :content "Hello, who are you?"}]
            results (ollama/chat messages)]
        (println results)
        (is (string? results))
        (is (= "Mocked chat response" results))))))

(deftest mock-completions-test
  (testing "Internal logic with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked result\"}"})]
      (is (= "Mocked result" (ollama/completions "test prompt"))))))

(deftest error-handling-test
  (testing "Error handling when API fails"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 500
                                         :body "Internal Server Error"})]
      (is (thrown? Exception (ollama/completions "test prompt"))))))

(deftest invalid-prompt-test
  (testing "Validation of invalid prompts"
    (is (thrown? Exception (ollama/completions nil)))
    (is (thrown? Exception (ollama/completions 123)))
    (is (thrown? Exception (ollama/completions [])))))

(deftest invalid-messages-test
  (testing "Validation of invalid messages"
    (is (thrown? Exception (ollama/chat nil)))
    (is (thrown? Exception (ollama/chat "not a collection")))
    (is (thrown? Exception (ollama/chat [{:role "invalid" :content "test"}])))))

(deftest chat-with-options-test
  (testing "Chat with custom options"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"message\": {\"content\": \"Mocked chat response\"}}}"})]
      (let [messages [{:role :user :content "Hello"}]
            result (ollama/chat messages {:model "llama2"})]
        (is (= "Mocked chat response" result))))))

(deftest configuration-test
  (testing "Configuration functions"
    ;; Test setting model
    (ollama/set-model! "test-model")
    (is (= "test-model" ollama/*default-model*))
    ;; Test setting base URL
    (ollama/set-base-url! "http://custom.url:1234")
    (is (= "http://custom.url:1234" ollama/*base-url*))
    ;; Reset to defaults
    (ollama/set-model! "llama3.2:3b")
    (ollama/set-base-url! "http://localhost:11434")))

(deftest mock-completions-with-model-test
  (testing "Completions with custom model"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked with custom model\"}"})]
      (let [result (ollama/completions "test" {:model "custom-model"})]
        (is (= "Mocked with custom model" result))))))

(defn- ndjson-stream [& objs]
  (java.io.ByteArrayInputStream.
   (.getBytes (apply str (map #(str (clojure.data.json/write-str %) "\n") objs)) "UTF-8")))

(deftest completions-stream-test
  (testing "Streaming completions delivers each fragment and returns the full text"
    (let [opts-seen (atom nil)
          chunks (atom [])]
      (with-redefs [clj-http.client/post (fn [_ opts]
                                           (reset! opts-seen opts)
                                           {:status 200
                                            :body (ndjson-stream {:response "Hel" :done false}
                                                                 {:response "lo" :done false}
                                                                 {:response "" :done true})})]
        (is (= "Hello" (ollama/completions-stream "test prompt" #(swap! chunks conj %))))
        (is (= ["Hel" "lo"] @chunks))
        (is (= :stream (:as @opts-seen)))
        (is (true? (get (clojure.data.json/read-str (:body @opts-seen)) "stream")))))))

(deftest chat-stream-test
  (testing "Streaming chat delivers each message fragment"
    (let [chunks (atom [])]
      (with-redefs [clj-http.client/post (fn [_ _]
                                           {:status 200
                                            :body (ndjson-stream {:message {:role "assistant" :content "Hi"} :done false}
                                                                 {:message {:role "assistant" :content " there"} :done false}
                                                                 {:message {:role "assistant" :content ""} :done true})})]
        (is (= "Hi there" (ollama/chat-stream [{:role :user :content "hello"}] #(swap! chunks conj %))))
        (is (= ["Hi" " there"] @chunks)))))
  (testing "Streaming errors throw ex-info"
    (with-redefs [clj-http.client/post (fn [_ _] {:status 404 :body (ndjson-stream {:error "model not found"})})]
      (is (thrown? clojure.lang.ExceptionInfo
                   (ollama/chat-stream [{:role :user :content "hello"}] identity))))
    (with-redefs [clj-http.client/post (fn [_ _] {:status 200 :body (ndjson-stream {:error "model crashed"})})]
      (is (thrown? clojure.lang.ExceptionInfo
                   (ollama/completions-stream "x" identity))))))

(defn test-all []
  (run-tests))