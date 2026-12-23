;; After a redefinition has returned, no thread that starts a call later may still get the old answer. No injected pauses.
(println "clojure" (clojure-version))
(defprotocol P (p [x])) (defprotocol PM :extend-via-metadata true (pm [x]))
(defrecord A []) (deftype B [])
(defmulti m identity) (defmulti h (fn [k] k))
(def ^:redef plain nil)
(def published (java.util.concurrent.atomic.AtomicLong. 0))
(defn check [label redefine! call secs]
  (.set published 0) (redefine! 0)
  (let [stop (+ (System/currentTimeMillis) (* 1000 secs)) bad (atom 0) calls (atom 0) errs (atom #{})
        readers (doall (repeatedly 3 #(future (loop [n 0] (if (< (System/currentTimeMillis) stop)
                   (let [before (.get published) v (try (call) (catch Throwable t (swap! errs conj (str (class t) (ex-message t))) Long/MAX_VALUE))] (when (< (long v) before) (swap! bad inc)) (recur (inc n))) (swap! calls + n))))))]
    (loop [i 1] (when (< (System/currentTimeMillis) stop) (redefine! i) (.set published i) (when (zero? (mod i 50)) (Thread/yield)) (recur (inc i))))
    (run! deref readers)
    (println label "| redefinitions" (.get published) "calls" @calls "| stale answers" @bad @errs)))
(let [a (->A) b (B.)]
  (check "extend, record     " (fn [i] (extend A P {:p (fn [_] i)})) #(p a) 5)
  (check "extend, superclass " (fn [i] (extend Object P {:p (fn [_] i)})) #(p b) 5)
  (check "extend, via meta   " (fn [i] (extend A PM {:pm (fn [_] i)})) #(pm a) 5)
  (check "defmethod          " (fn [i] (.addMethod ^clojure.lang.MultiFn m :k (fn [_] i))) #(m :k) 5)
  (check "defmethod :default " (fn [i] (.addMethod ^clojure.lang.MultiFn m :default (fn [_] i))) #(m [1 2]) 5)
  (check "alter-var-root     " (fn [i] (alter-var-root #'plain (constantly i))) (fn [] plain) 5))
;; hierarchy: derive then call
(dotimes [i 3000] (.addMethod ^clojure.lang.MultiFn h (keyword "h" (str "t" i)) (constantly i)))
(.addMethod ^clojure.lang.MultiFn h :default (constantly -1))
(let [bad (atom 0) cur (atom -1) stop (atom false)
      rs (doall (repeatedly 3 #(future (while (not @stop) (let [c @cur] (when (and (>= c 0) (not= c (h (keyword "c" (str "c" c))))) (swap! bad inc)))))))]
  (dotimes [i 3000] (h (keyword "c" (str "c" i))) (derive (keyword "c" (str "c" i)) (keyword "h" (str "t" i))) (reset! cur i))
  (reset! stop true) (run! deref rs) (println "derive              | derivations 3000 | stale answers" @bad))
(shutdown-agents)
