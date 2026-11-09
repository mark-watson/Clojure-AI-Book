(ns deeplearning-dl4j-clj.core-test
  (:require [clojure.test :refer :all]
            [deeplearning-dl4j-clj.wisconsin-data :as wd]))

(deftest wisconsin-dl4j-test
  (testing "DL4J Wisconsin breast cancer classification achieves >80% accuracy"
    (let [{:keys [correct total accuracy]} (wd/train-and-evaluate)]
      (is (= 23 total))
      (is (>= correct 19))
      (is (> accuracy 0.8)))))
