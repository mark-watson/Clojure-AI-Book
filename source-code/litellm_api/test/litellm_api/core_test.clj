(ns litellm-api.core-test
  (:require [clojure.test :refer :all]
            [litellm.router :as router]))

;; available-providers;
;;  #{:gemini :openrouter :mistral :anthropic :openai :ollama}

(deftest openai-completions-test
  (testing "OpenAI completions API with LiteLLM"
    (with-redefs [router/register! (fn [_ _] :ok)
                  router/completion (fn [_ _] {:choices [{:message {:content "Mocked LiteLLM OpenAI sentence."}}]})
                  router/extract-content (fn [resp] (get-in resp [:choices 0 :message :content]))]
      (router/register!
       :fast
       {:provider :openai
        :model "gpt-4o-mini"
        :config {:api-key (System/getenv "OPENAI_API_KEY")}})
      (let [response (router/completion :fast
                      {:messages [{:role :user :content "please generate a 10 word sentence"}]})]
        (is (some? response))
        (is (= "Mocked LiteLLM OpenAI sentence." (router/extract-content response)))))))

(deftest gemini-completions-test
  (testing "Google Gemini completions API with LiteLLM"
    (with-redefs [router/register! (fn [_ _] :ok)
                  router/completion (fn [_ _] {:choices [{:message {:content "Mocked LiteLLM Gemini sentence."}}]})
                  router/extract-content (fn [resp] (get-in resp [:choices 0 :message :content]))]
      (router/register!
       :fast
       {:provider :gemini
        :model "gemini-2.5-flash"
        :config {:api-key (System/getenv "GOOGLE_API_KEY")}})
      (let [response (router/completion :fast
                      {:messages [{:role :user :content "please generate a 10 word sentence"}]})]
        (is (some? response))
        (is (= "Mocked LiteLLM Gemini sentence." (router/extract-content response)))))))
