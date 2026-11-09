(defproject webscraping "0.1.0-SNAPSHOT"
  :description "Demonstration of using Java Jsoup library"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [org.jsoup/jsoup "1.22.1"]]
  :main webscraping.core
  :repl-options {:init-ns webscraping.core})
