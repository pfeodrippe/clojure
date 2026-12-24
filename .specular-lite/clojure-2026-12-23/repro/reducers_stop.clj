;; 41. clojure.core.reducers/flatten doesn't stop: after `reduced` it goes on with the next inner collection
(println (clojure-version))
(require '[clojure.core.reducers :as r])
(def xs [[1 2 -1 3] [4 5]])
(println "take-while pos? after r/flatten:" (into [] (r/take-while pos? (r/flatten xs))) "after r/mapcat:" (into [] (r/take-while pos? (r/mapcat identity xs))) "with seqs:" (vec (take-while pos? (flatten xs))))
(println "read until the first negative number, infinite source:" (deref (future (reduce (fn [a x] (if (neg? x) (reduced a) (+ a x))) 0 (r/flatten (r/map (fn [i] [i (- i)]) (iterate inc 1))))) 3000 :HANGS))
(System/exit 0)
