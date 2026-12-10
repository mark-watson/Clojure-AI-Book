(ns gemini-api.core-test
  (:require [clojure.test :refer :all]
            [gemini-api.core :refer :all]
            [clojure.string]
            [clojure.data.json]))

(def some-text
  "Jupiter is the fifth planet from the Sun and the largest in the Solar System. It is a gas giant with a mass one-thousandth that of the Sun, but two-and-a-half times that of all the other planets in the Solar System combined. Jupiter is one of the brightest objects visible to the naked eye in the night sky, and has been known to ancient civilizations since before recorded history. It is named after the Roman god Jupiter.[19] When viewed from Earth, Jupiter can be bright enough for its reflected light to cast visible shadows,[20] and is on average the third-brightest natural object in the night sky after the Moon and Venus.")

(deftest completions-test
  (testing "gemini completions API"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"He walked to the river bank.\"}]}}]}"})]
      (let [results (gemini-api.core/generate-content "He walked to the river")]
        (is (string? results))
        (is (= "He walked to the river bank." results))))))

(deftest summarize-test
  (testing "gemini summarize API"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Jupiter is a gas giant.\"}]}}]}"})]
      (let [results (gemini-api.core/summarize some-text)]
        (is (string? results))
        (is (= "Jupiter is a gas giant." results))))))

(deftest question-answering-test
  (testing "gemini question-answering API"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Luxor, Egypt.\"}]}}]}"})]
      (let [results (gemini-api.core/generate-content "Where is the Valley of Kings?")]
        (is (= "Luxor, Egypt." results))))))

;; ── Google Search (grounding) ─────────────────────────────────────────────────

(deftest search-test
  (testing "gemini Google Search grounding API"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Rich Hickey created Clojure.\"}]},\"groundingMetadata\":{\"groundingChunks\":[{\"web\":{\"title\":\"Clojure\",\"uri\":\"https://clojure.org\"}}]}}]}"})]
      (let [[text citations]
            (gemini-api.core/generate-with-search-and-citations
             "Who wrote the Clojure programming language?")]
        (is (= "Rich Hickey created Clojure." text))
        (is (= [{:title "Clojure" :uri "https://clojure.org"}] (vec citations)))))))

;; ── Tool / Function calling ───────────────────────────────────────────────────

(defn- mock-get-weather
  "Fake weather lookup – no real HTTP call; just returns a canned string."
  [{:keys [location]}]
  (str "It is 72°F and sunny in " location "."))

(def ^:private weather-tool-def
  {:name        "get_weather"
   :description "Returns current weather conditions for a given city."
   :parameters  {:type       "OBJECT"
                 :properties {:location {:type        "STRING"
                                         :description "The name of the city."}}
                 :required   ["location"]}})

(deftest tool-use-test
  (testing "gemini function/tool calling API"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"functionCall\":{\"name\":\"get_weather\",\"args\":{\"location\":\"Paris\"}}}]}}]}"})]
      (let [result
            (gemini-api.core/generate-with-tools
             "What is the weather like in Paris right now?"
             [weather-tool-def]
             {"get_weather" mock-get-weather})]
        (is (map? result))
        (is (contains? result :function-call))
        (is (= "It is 72°F and sunny in Paris." (:result result)))))))

(deftest chat-session-test
  (testing "stateful chat-turn appends user and model turns"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hello there!\"}]}}]}"})]
      (let [session (gemini-api.core/make-chat-session)
            reply (gemini-api.core/chat-turn session "Hi")]
        (is (= "Hello there!" reply))
        (is (= 2 (count @session)))))))
(deftest api-key-and-errors-test
  (testing "API key is sent in a header, not the URL"
    (let [captured (atom nil)]
      (with-redefs [gemini-api.core/google-api-key "secret-key"
                    clj-http.client/post (fn [url opts]
                                           (reset! captured [url opts])
                                           {:status 200
                                            :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}"})]
        (generate-content "hi")
        (let [[url opts] @captured]
          (is (not (clojure.string/includes? url "secret-key")))
          (is (= "secret-key" (get-in opts [:headers "x-goog-api-key"])))))))
  (testing "non-2xx responses throw ex-info with status and body"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post (fn [_ _] {:status 400 :body "bad request"})]
      (let [e (try (generate-content "hi") nil (catch clojure.lang.ExceptionInfo e e))]
        (is (= 400 (:status (ex-data e))))
        (is (= "bad request" (:body (ex-data e)))))))
  (testing "a failed chat turn leaves the session unchanged"
    (with-redefs [gemini-api.core/google-api-key "test-key"
                  clj-http.client/post (fn [_ _] {:status 200 :body "{\"candidates\":[]}"})]
      (let [session (make-chat-session)]
        (is (nil? (chat-turn session "Hi")))
        (is (= [] @session)))))
  (testing "tool definitions are passed through unchanged"
    (let [sent (atom nil)]
      (with-redefs [gemini-api.core/google-api-key "test-key"
                    clj-http.client/post (fn [_ opts]
                                           (reset! sent (clojure.data.json/read-str (:body opts) :key-fn keyword))
                                           {:status 200
                                            :body "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"no tool\"}]}}]}"})]
        (is (= {:text "no tool"} (generate-with-tools "hi" [weather-tool-def] {})))
        (is (= [weather-tool-def]
               (get-in @sent [:tools 0 :functionDeclarations])))))))
