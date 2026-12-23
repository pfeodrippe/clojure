;; Deterministic, no threads. A protocol method fn that is given metadata stops working (1.13 master); works in 1.12.6.
(println "clojure" (clojure-version))
(defprotocol Shape (area [s]))
(defrecord Circle [r])
(defrecord Square [a] Shape (area [_] (* a a)))
(extend-type Circle Shape (area [c] (* 3 (:r c) (:r c))))
(defn traced [f] (vary-meta f assoc :traced true))          ; what instrumentation, registries and schema libraries do
(defn try* [f x] (try (f x) (catch Throwable t (str (.getSimpleName (class t)) ": " (ex-message t)))))
(println "extend-type, plain fn     :" (try* area (->Circle 2)))
(println "extend-type, with metadata:" (try* (traced area) (->Circle 2)))
(println "inline impl, with metadata:" (try* (traced area) (->Square 2)))
(println "core protocol fn          :" (try* (with-meta clojure.core.protocols/datafy {:a 1}) {:x 1}))
(println "inst-ms*                  :" (try* (with-meta inst-ms* {:a 1}) #inst "2020-01-01"))
(shutdown-agents)
