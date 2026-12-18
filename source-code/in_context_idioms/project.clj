(defproject in-context-idioms "0.1.0-SNAPSHOT"
  :description "Clojure 1.13 map destructuring, selector, and information-oriented idioms inspired by Rich Hickey's 'In Context' keynote"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.13.0-alpha12"]]
  :repl-options {:init-ns in-context-idioms.core}
  :main in-context-idioms.core)
