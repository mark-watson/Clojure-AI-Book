(defproject litellm-api "0.1.0-SNAPSHOT"
  :description "LiteLLM Clojure client examples for OpenAI and Gemini"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [clj-http "3.12.3"]
                 [org.clojure/data.json "2.5.2"]
                 [tech.unravel/litellm-clj "0.3.0-alpha"]
                 [metosin/malli "0.20.0-alpha2"]]
  :repl-options {:init-ns litellm-api.core-test})
