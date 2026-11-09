(defproject opennlp-clj "0.1.0-SNAPSHOT"
  :description "Clojure wrapper for Apache OpenNLP natural language processing"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :source-paths      ["src"]
  :java-source-paths ["src-java"]
  :javac-options     ["-target" "17" "-source" "17"]

  :dependencies [[org.clojure/clojure "1.12.6"]
                 [org.apache.opennlp/opennlp-tools "2.5.3"]]
  :repl-options {:init-ns opennlp-clj.core})
