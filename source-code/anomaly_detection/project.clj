(defproject anomaly-detection-clj "0.1.0-SNAPSHOT"
  :description "Example of Clojure using Java Anomaly Detection code"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [commons-io/commons-io "2.22.0"]
                 [org.clojure/data.csv "1.1.0"]
                 [incanter "1.9.3"]]
  :source-paths      ["src"]
  :java-source-paths ["src-java"]
  :javac-options     ["-target" "17" "-source" "17"]
  :main ^:skip-aot anomaly-detection-clj.core
  :target-path "target/%s"
  :profiles {:uberjar {:aot :all
                       :jvm-opts ["-Dclojure.compiler.direct-linking=true"]}})
