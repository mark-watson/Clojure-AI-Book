(ns apps.core-test
  (:require [clojure.test :refer :all]
            [apps.hello :as hello]
            [apps.chat :as chat]
            [apps.pdf-viewer :as pdf]))

(deftest hello-app-test
  (testing "greet updates *greeting signal for empty and non-empty names"
    (reset! hello/*name {:text ""})
    (hello/greet)
    (is (= "Please enter your name first!" @hello/*greeting))
    (reset! hello/*name {:text "Mark"})
    (hello/greet)
    (is (= "Hello, Mark!" @hello/*greeting))))

(deftest chat-app-test
  (testing "call-ollama extracts :content from :message response map"
    (with-redefs [chat/http-post (fn [_ _ _]
                                   "{\"message\":{\"role\":\"assistant\",\"content\":\"Hello from Ollama\"}}")]
      (is (= "Hello from Ollama"
             (chat/call-ollama "Hi" [])))))

  (testing "call-openai extracts assistant content from choices"
    (with-redefs [chat/openai-api-key (fn [] "test-key")
                  chat/http-post (fn [_ _ _]
                                   "{\"choices\":[{\"message\":{\"content\":\"Hello from OpenAI\"}}]}")]
      (is (= "Hello from OpenAI"
             (chat/call-openai "Hi" []))))))

(deftest pdf-viewer-state-test
  (testing "initial PDF viewer state signals"
    (is (= 0 @pdf/*page-count))
    (is (= 1 @pdf/*page-num))
    (is (nil? @pdf/*error-msg))))
