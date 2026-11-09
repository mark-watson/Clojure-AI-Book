(defproject humble-ui-app-dev "0.1.0-SNAPSHOT"
  :description "Humble UI desktop applications in Clojure (Hello, AI Chat, PDF Viewer)"
  :url "https://markwatson.com"
  :license {:name "Apache License 2.0"
            :url "https://www.apache.org/licenses/LICENSE-2.0"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [io.github.humbleui/humbleui "0.4.0"]
                 [io.github.humbleui/skija-macos-arm64 "0.143.13"]
                 [org.apache.pdfbox/pdfbox "3.0.4"]
                 [org.clojure/data.json "2.5.2"]]
  :main ^:skip-aot apps.hello)
