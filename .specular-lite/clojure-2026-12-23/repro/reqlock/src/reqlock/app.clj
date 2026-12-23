(ns reqlock.app)
(def answers (doall (pmap (fn [s] ((requiring-resolve s) "a b")) '[clojure.string/upper-case clojure.set/union reqlock.plugin/run])))
