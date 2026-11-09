(defproject gemini-api "0.1.0-SNAPSHOT"
  :description "Gemini API client for Clojure"
  :url "https://markwatson.com"
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [clj-http "3.12.3"]
                 [org.clojure/data.json "2.5.2"]
                 [org.clojure/tools.logging "1.3.1"]]
  :repl-options {:init-ns gemini-api.core}
  :profiles {:dev {:dependencies [[org.clojure/test.check "1.1.1"]]
                   :plugins [[lein-cljfmt "0.8.0"]]}})
