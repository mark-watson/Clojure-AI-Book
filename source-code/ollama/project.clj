(defproject ollama-api "0.1.0-SNAPSHOT"
  :description "A Clojure library for interacting with the Ollama API."
  :url "https://github.com/mark-watson/clojure-ai-book"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [clj-http "3.12.3"]
                 [org.clojure/data.json "2.5.2"]
                 [org.clojure/spec.alpha "0.5.238"]]
  :profiles {:dev {:dependencies [[org.clojure/test.check "1.1.1"]]}}
  :repl-options {:init-ns ollama-api.core}
  :test-paths ["test"]
  :main examples.example
  :aot [examples.example])
