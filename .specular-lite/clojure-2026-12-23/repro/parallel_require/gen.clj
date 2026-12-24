(doseq [i (range 100)]
  (let [d (java.io.File. (str "gen/g" i))] (.mkdirs d)
    (spit (str d "/base.clj") (str "(ns g" i ".base)\n(defprotocol P (p [x]))\n(defmulti m :k)\n(defonce state (atom {}))\n"))
    (doseq [[n t] {"a" "String" "b" "Long" "c" "clojure.lang.Keyword" "d" "clojure.lang.Symbol"}]
      (spit (str d "/" n ".clj") (str "(ns g" i "." n " (:require [g" i ".base :as b]))\n(extend-protocol b/P " t " (p [x] :" n "))\n(defmethod b/m :" n " [_] :" n ")\n(swap! b/state assoc :" n " 1)\n")))))
(println "generated")
