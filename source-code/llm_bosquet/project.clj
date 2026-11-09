(defproject llm-bosquet "0.1.0-SNAPSHOT"
  :description "Bosquet LLM prompt templating and chaining example in Clojure"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [io.github.zmedelis/bosquet "2024.08.08"]]
  :repl-options {:init-ns llm-bosquet.core})
