# Web Scraping

I often write software to automatically collect and use data from the web and other sources. As a practical matter, much of the data that many people use for machine learning comes from either the web or from internal data sources. This section provides some guidance and examples for getting text data from the web.

Before we start a technical discussion about web scraping I want to point out that much of the information on the web is copyright and the first thing that you should do is to read the terms of service for web sites to insure that your use of "scraped" or "spidered" data conforms with the wishes of the persons or organizations who own the content and pay to run scraped web sites.

## Web Scraping Using the **jsoup** Library

We will use the MIT licensed Java library [jsoup](http://jsoup.org/). One reason I selected **jsoup** for the examples in this chapter out of many fine libraries that provide similar functionality is the particularly nice documentation, especially [The **jsoup Cookbook**](http://jsoup.org/cookbook/) which I urge you to bookmark as a general reference. In this chapter I will concentrate on just the most frequent web scraping use cases that I use in my own work: getting all plain text and links from a web site. It should be straightforward for you to take the following example and extend it with whatever else you may need from the **jsoup Cookbook**.

We need to require the **jsoup** dependency in the project file:

{lang="clojure",linenos=on}
~~~~~~~~
(defproject webscraping "0.1.0-SNAPSHOT"
  :description "Demonstration of using Java Jsoup library"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]
                 [org.jsoup/jsoup "1.22.1"]]
  :main webscraping.core
  :repl-options {:init-ns webscraping.core})
~~~~~~~~

{width: "80%"}
![Architecture for web scraping example](FIG_webscraping.jpg)

The example code for this chapter uses **jsoup** to get the complete plain text and also the anchor (**<a href=...**) data for a web page. In reading the following code let's start at the end: lines 18-34 where we fetch data from a web site as a **jsoup** document object. Once we have this document object, we use the Java method **text** to get plain text. On line 30 we use the utility function **get-html-anchors** that is defined in lines 6-16. On line 7 we search for all anchor patterns `"a[href]"`. For each anchor, we extract the trimmed link text with `(. anchor text)` and resolve relative or absolute target URIs using Jsoup's built-in `(. anchor absUrl "href")` method.

{lang="clojure",linenos=on}
~~~~~~~~
(ns webscraping.core
  (:require [clojure.string :as str]))

(import (org.jsoup Jsoup))

(defn get-html-anchors [jsoup-web-page-contents]
  (let [anchors (. jsoup-web-page-contents select "a[href]")]
    (->> anchors
         (map (fn [anchor]
                (try
                  {:text (str/trim (. anchor text))
                   :uri (. anchor absUrl "href")}
                  (catch Exception e
                    (binding [*out* *err*] (println (str "Error processing anchor: " (.getMessage e) " on page: " (. jsoup-web-page-contents title))))
                    nil))))
         (filterv some?))))

(defn fetch-web-page-data
  "Get the <a> anchor data and full text from a web URI"
  [a-uri]
  (try
    (let [doc
          (->
            (. Jsoup connect a-uri)
            (.userAgent
              "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.0; rv:77.0) Gecko/20100101 Firefox/77.0")
            (.timeout 20000)
            (.get))
          all-page-text (. doc text)
          anchors (get-html-anchors doc)]
      {:page-text all-page-text :anchors anchors})
    (catch Exception e
      (binding [*out* *err*] (println (str "Error fetching page " a-uri ": " (.getMessage e))))
      {:page-text nil :anchors []})))
~~~~~~~~

On lines 25-26 I am setting the same user agent as my local web browser. In principle I would prefer making up a user agent name that contains my name and why I am spidering data, but in practice some web sites refuse requests from non-standard agents.

Let's look at the test code for fetching text and links from my personal web site and verifying relative and absolute URI resolution:

{lang="clojure",linenos=on}
~~~~~~~~
(ns webscraping.core-test
  (:require [clojure.test :refer :all]
            [clojure.pprint :as pp]
            [clojure.string :as str]
            [webscraping.core :refer :all])
  (:import (org.jsoup Jsoup)))

(deftest no-anchors-test
  (testing "Page with no anchor tags"
    (let [html-doc (Jsoup/parse "<html><body><p>No links here.</p></body></html>")
          anchors (get-html-anchors html-doc)]
      (is (empty? anchors) "Expected no anchors from HTML with no links"))))

(deftest relative-and-absolute-uris-test
  (testing "Anchor URI resolution for relative and absolute paths"
    (let [base-uri "http://example.com/docs/"
          html-content "<html><body><a href=\"/page1\">Page 1</a> <a href=\"http://domain.com/page2\">Page 2</a> <a href=\"../page3\">Page 3</a> <a href=\"sub/page4\">Page 4</a><a href=\"page5.html\">Page 5</a></body></html>"
          html-doc (. Jsoup parse html-content base-uri)
          anchors (get-html-anchors html-doc)
          uris (set (map :uri anchors))]
      (is (contains? uris "http://example.com/page1"))
      (is (contains? uris "http://domain.com/page2"))
      (is (contains? uris "http://example.com/page3"))
      (is (contains? uris "http://example.com/docs/sub/page4"))
      (is (contains? uris "http://example.com/docs/page5.html")))))
~~~~~~~~

Output might look like (most of the output is not shown):

{lang="json",linenos=off}
~~~~~~~~
{:page-text
 "Mark Watson: AI Practitioner and Lisp Hacker ...",
 :anchors
 ({:text "Read my Blog",
   :uri "https://mark-watson.blogspot.com"}
  {:text "Fun stuff",
   :uri "https://markwatson.com#fun"}
  {:text "My Books",
   :uri "https://markwatson.com#books"}
  {:text "My Open Source Projects",
   :uri "https://markwatson.com#opensource"}
 ...
  {:text "leanpub",
   :uri "https://leanpub.com/u/markwatson"}
  {:text "GitHub",
   :uri "https://github.com/mark-watson"}
  {:text "LinkedIn",
   :uri "https://www.linkedin.com/in/marklwatson/"}
  {:text "Twitter",
   :uri "https://twitter.com/mark_l_watson"}
... )}
~~~~~~~~

For training data for machine learning it is useful to just grab all text on a web page and assume that common phrases dealing with web navigation, etc., will be dropped from learned models because they occur in many different training examples for different classifications.

I find the **jsoup** library to be robust for fetching and parsing HTML data from web pages. As we have seen, it is straightforward to use **jsoup** in Clojure projects.

## Optional Practice Problems

1. **Hyperlink Classification**: Extend the scraper in `source-code/webscraping` to extract all `href` attributes from the target webpage and filter them into external vs. internal links.
2. **Resilience & Retries**: Add robust error handling and a retry mechanism (e.g., with exponential backoff) for HTTP requests that fail or timeout.
3. **Table Parser**: Extract tabular data from a target webpage and parse it into a sequence of Clojure maps with column headers as keys.
