;; Parallel eval, as REPL servers do. Checks every result. No injected pauses.
(println "clojure" (clojure-version))
(let [secs (Long/parseLong (first *command-line-args*)) stop (+ (System/currentTimeMillis) (* 1000 secs)) errs (atom {}) n (atom 0)
      user-ns *ns*
      forms (fn [t i] (let [k (keyword (str "k" t "-" i)) s (symbol (str "v" t "_" (mod i 50))) R (symbol (str "R" t "_" (mod i 20))) P (symbol (str "P" t "_" (mod i 20))) f (symbol (str "pf" t "_" (mod i 20))) M (symbol (str "m" t "_" (mod i 20)))]
        [[(list 'let ['x {k i}] (list k 'x)) i] [(list 'quote [k {k [i "s" 'a/b #{k}]} 1/3 2.5 \c]) [k {k [i "s" 'a/b #{k}]} 1/3 2.5 \c]]
         [`(do (def ~s {~k ~i}) (~k ~s)) i] [`(do (defrecord ~R [~'a ~'b]) (:a (~(symbol (str "->" R)) ~i 2))) i]
         [`(do (defprotocol ~P (~f [~'x])) (extend-protocol ~P Long (~f [~'x] (+ ~'x ~i)) String (~f [~'x] ~k)) [(~f 1) (~f "a")]) [(inc i) k]]
         [`(do (defmulti ~M :t) (defmethod ~M ~k [~'x] ~i) (~M {:t ~k})) i] [`(let [~'f (fn [~'a ~'b & ~'c] [~'a ~'b ~'c ~k])] (~'f 1 2 3 4)) [1 2 '(3 4) k]]
         [`(case ~k ~k ~i :other 0) i] [`((fn [{:keys [~'a ~'b] :or {~'b ~i}}] [~'a ~'b]) {:a ~k}) [k i]] [`(reduce + (map (fn [^long ~'x] (* ~'x ~i)) (range 5))) (* 10 i)]
         [`(try (throw (ex-info "x" {:k ~k})) (catch Exception ~'e (:k (ex-data ~'e)))) k] [`(.apply (reify java.util.function.Function (apply [~'_ ~'x] [~'x ~k])) 1) [1 k]]]))]
  (run! deref (doall (for [t (range 4)] (future (binding [*ns* user-ns] (loop [i 0] (when (< (System/currentTimeMillis) stop)
     (doseq [[form want] (forms t i)] (let [got (try (eval form) (catch Throwable e (str "THROWS " (class e) (ex-message e) (some-> e .getCause ex-message))))] (swap! n inc) (when-not (= got want) (swap! errs update (subs (str (pr-str (first form)) " " got) 0 (min 160 (count (str (pr-str (first form)) " " got)))) (fnil inc 0)))))
     (recur (inc i)))))))))
  (println "evals" @n "| wrong or failed" (reduce + 0 (vals @errs)) (take 4 @errs)))
(shutdown-agents)
