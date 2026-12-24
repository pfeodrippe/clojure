;; 24. A type hint on a macro call wraps the expansion in (identity ...): recur is no longer in tail position,
;;     and a hinted loop in a deftype method becomes a closure that cannot set! the fields (Compiler.java:7609-7613)
(println (clojure-version))
(defmacro t [label form] `(println ~label "=>" (try (pr-str (eval '~form)) (catch Throwable e# (str "does not compile: " (ex-message (or (ex-cause e#) e#)))))))
(t "recur inside ^String (when ...)   " ((fn [n] ^String (when (pos? n) (recur (dec n)))) 3))
(t "recur inside ^String (if-let ...) " ((fn [xs] ^String (if-let [x (first xs)] (recur (rest xs)) "done")) [1 2]))
(t "recur inside ^String (cond ...)   " (loop [xs [1 2 3]] ^String (cond (next xs) (recur (next xs)) :else (str (first xs)))))
(defprotocol Step (step [this]))
(t "set! inside ^long (loop ...)      " (do (deftype Counter [^:unsynchronized-mutable ^long n] Step
     (step [_] ^long (loop [i 0] (if (< i 10) (do (set! n (inc n)) (recur (inc i))) n)))) (step (->Counter 0))))
(t "the same without the hint         " (do (deftype Counter2 [^:unsynchronized-mutable ^long n] Step
     (step [_] (loop [i 0] (if (< i 10) (do (set! n (inc n)) (recur (inc i))) n)))) (step (->Counter2 0))))
