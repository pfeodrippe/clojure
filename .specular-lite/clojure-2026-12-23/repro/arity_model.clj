;; no bug expected: every fixed and variadic arity called directly, through apply, a var, partial, a proxy, a primitive hint, with 0 to 25 arguments
(println (clojure-version) "direct linking:" (:direct-linking *compiler-options*))
(def bad (atom {})) (def n (atom 0))
(defn chk [k want got] (swap! n inc) (when-not (= want got) (swap! bad update k (fnil conj []) [want got])))
(defn tryv [f] (try (f) (catch Throwable t (.getSimpleName (class t)))))
(defn syms [p k] (mapv #(symbol (str p %)) (range k)))
(doseq [req (range 0 21) fixed (sort (set [nil 0 1 (max 0 (dec req)) (quot req 2)])) :when (or (nil? fixed) (< fixed req) (= fixed req 0))]
  (let [fixed (when (and fixed (< fixed req)) fixed)
        ps (syms "p" req) arities (cond-> [(list (conj ps '& 'r) [:var ps 'r])] fixed (conj (list (syms "q" fixed) [:fix (syms "q" fixed)])))
        nm (gensym "f") _ (eval (list* 'defn nm arities)) v (resolve nm) f @v
        want (fn [k] (cond (= k fixed) [:fix (vec (range k))] (>= k req) [:var (vec (range req)) (seq (range req k))] :else "ArityException"))]
    (doseq [k (range 0 26)]
      (let [args (range k) w (want k)]
        (chk [:direct] w (tryv #(eval (list* nm args)))) (chk [:local] w (tryv #(eval `(let [g# ~nm] (g# ~@args))))) (chk [:var] w (tryv #(eval (list* `(var ~nm) args))))
        (chk [:apply] w (tryv #(apply f args))) (chk [:apply-vec] w (tryv #(apply f (vec args)))) (chk [:apply-var] w (tryv #(apply v args)))
        (doseq [s [1 2 3 4 5] :when (<= s k)] (chk [:apply-split s] w (tryv #(eval `(apply ~nm ~@(take s args) ~(vec (drop s args)))))))
        (doseq [s [0 1 2 3 4 5] :when (<= s k)] (chk [:partial s] w (tryv #(apply (apply partial f (take s args)) (drop s args)))) (chk [:partial-direct s] w (tryv #(eval `((partial ~nm ~@(take s args)) ~@(drop s args))))))
        (chk [:meta] w (tryv #(apply (with-meta f {:a 1}) args))) (chk [:comp] w (tryv #(apply (comp identity f) args))) (chk [:juxt] (if (string? w) w [w w]) (tryv #(apply (juxt f f) args))) (chk [:fnil] w (tryv #(if (pos? k) (apply (fnil f 0) nil (rest args)) (f))))
        (chk [:infinite] (if (>= 25 req) :ok w) (tryv #(let [[t] (eval `(apply (fn ~(conj ps '& 'r) [:ok (take 2 ~'r)]) (range)))] t)))))
    (ns-unmap *ns* nm)))
(println @n "calls compared, wrong:" (reduce + (map count (vals @bad)))) (doseq [[k v] @bad] (println k (count v) (first v)))
