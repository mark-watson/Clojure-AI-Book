(defproject gemini-java-api "0.1.0-SNAPSHOT"
  :description "Clojure wrapper for the official Google GenAI Java SDK"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [clj-http "3.12.3"]
                 [org.clojure/data.json "2.5.2"]
                 [com.google.genai/google-genai "1.45.0"]]
  :repl-options {:init-ns gemini-java-api.core})
