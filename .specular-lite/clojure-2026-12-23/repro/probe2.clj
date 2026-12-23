(println "clojure" (clojure-version))
;; 1. two lazy seqs over the same eduction body
(let [runs (atom 0) ids (concat (eduction (map (fn [i] (swap! runs inc) (Object.))) (range 3)))   ; (concat x) = (lazy-seq x)
      all (concat [] ids)]
  (println "nested lazy over eduction: same elements?" (= (vec all) (vec ids)) "| mapping fn ran" @runs "times for 3 elements"))
(let [runs (atom 0) ids (eduction (map (fn [i] (swap! runs inc) i)) (range 3)) s (concat [] (concat [] ids)) ]
  (dorun s) (dorun s) (println "one consumer twice:" @runs))
;; 2. letfn shapes with final closure fields
(defmacro t [n & b] `(println ~n (try (do ~@b) (catch Throwable e# (str (class e#) " " (ex-message e#))))))
(t "letfn mutual" (letfn [(ev? [n] (if (zero? n) true (od? (dec n)))) (od? [n] (if (zero? n) false (ev? (dec n))))] (ev? 1001)))
(t "letfn meta" (eval '(letfn [(^{:doc "x"} a [] (b)) (^:foo b [] 2)] (a))))
(t "letfn ret hint" (eval '(letfn [(a ^long [^long x] (b x)) (b ^long [^long x] (inc x))] (a 1))))
(t "letfn* fn meta" (eval '(letfn* [a ^{:m 1} (fn* a ([] (b))) b (fn* b ([] 3))] (a))))
(t "letfn* once" (eval '(letfn* [a (^:once fn* a [] (b)) b (^:once fn* b [] 4)] (a))))
(t "letfn* let init" (eval '(letfn* [a (let [z 1] (fn* a ([] (+ z (b))))) b (fn* b ([] 3))] (a))))
(t "letfn* reify init" (eval '(letfn* [a (reify clojure.lang.IFn (invoke [_] (b))) b (fn* b ([] 3))] (a))))
(t "letfn* macro init" (eval '(letfn* [a (fn a [] (b)) b (fn b [] 5)] (a))))
(t "letfn closes locals" (let [x 10] (letfn [(a [] (+ x (b))) (b [] (inc x))] (a))))
(t "letfn nested in fn" (let [f (fn [x] (letfn [(a [] #(b)) (b [] (delay (+ x (c)))) (c [] x)] @((a))))] (f 4)))
(t "letfn in loop" (loop [i 0 r []] (if (< i 3) (recur (inc i) (conj r (letfn [(a [] (b)) (b [] i)] (a)))) r)))
(t "letfn with-meta fn" (eval '(let [y 3] (letfn [(a [] ^{:k 1} (fn [] (b y))) (b [v] (inc v))] ((a))))))
(shutdown-agents)
