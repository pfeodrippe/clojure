;; random programs: compiled result, exception and order of side effects against a small interpreter. Usage: comp_model.clj SEED N
(println (clojure-version))
(def ^ThreadLocal logs (ThreadLocal/withInitial (reify java.util.function.Supplier (get [_] (java.util.ArrayList.)))))
(defn tr [n x] (.add ^java.util.ArrayList (.get logs) n) x)
(def ^:dynamic *dyn* 5)
(definterface Prims (^long ll [^long x]) (^double dd [^double x]) (^int ii [^int x]) (^boolean bb [^boolean x]) (^Object oo [^Object x]))
(def ^Prims P (reify Prims (ll [_ x] (inc x)) (dd [_ x] (+ x 0.5)) (ii [_ x] x) (bb [_ x] (not x)) (oo [_ x] x)))
(def ^:dynamic rnd nil)
(defn ri [n] (long (.nextInt ^java.util.Random rnd (int n))))
(defn pick [v] (nth v (ri (count v))))
(def ^:dynamic ids (atom 0))
(defn sy [] (symbol (str (pick ["a" "b" "c" "x"]) (if (zero? (ri 3)) "" (swap! ids inc)))))
(declare gen)
(defn locals [env t] (for [[s ty] env :when (or (= t :any) (= ty t) (and (= t :num) (#{:num :long :double} ty)))] s))
(defn numc [t] (case t :long (- (ri 9) 3) :double (pick [0.5 1.0 2.5 -1.0]) (if (zero? (ri 3)) (pick [0.5 1.5]) (ri 6))))
(defn leaf [env t] (let [ls (seq (locals env t))] (if (and ls (pos? (ri 3))) (pick (vec ls)) (case t (:long :double :num) (numc t) :bool (pick [true false]) (pick [nil true false 1 2.5 :k "s" 'nil])))))
(defn gen [env t d]
  (if (<= d 0) (leaf env t)
    (let [g (fn ([ty] (gen env ty (dec d))) ([e ty] (gen e ty (dec d)))) any #(g (pick [:any :long :double :bool :num]))
          common [#(list 'if (g (pick [:any :bool])) (g t) (g t)) #(list 'do (any) (g t)) #(list 'tr (swap! ids inc) (g t)) #(list 'tr (swap! ids inc) (g t))
                  #(let [n (inc (ri 3))] (loop [i 0 e env b []] (if (= i n) (list 'let b (gen e t (dec d))) (let [ty (pick [:any :long :double :num]) s (sy)] (recur (inc i) (assoc e s ty) (conj b s (gen e ty (dec d))))))))
                  #(let [i (sy) a (symbol (str "acc" (swap! ids inc))) at (if (#{:long :double} t) t :any) e (assoc env i :long a at)] ;; a loop that counts to a small limit
                     (list 'loop [i 0 a (g at)] (list 'if (list '< i (inc (ri 4))) (list 'recur (list 'inc i) (gen e at (dec d))) (if (= at t) a (gen e t (dec d))))))
                  #(list 'try (g t) (list 'catch 'Throwable 'ex (g t)) ) #(list 'try (g t) (list 'finally (any))) #(list 'try (g t) (list 'catch 'ArithmeticException 'ex (any)) (list 'finally (any)))
                  #(let [s (sy) s2 (symbol (str "q" (swap! ids inc))) ty (pick [:any :long :double]) h (case ty :long (with-meta s {:tag 'long}) :double (with-meta s {:tag 'double}) s)] (list (list 'fn [h s2] (gen (assoc env s ty s2 :any) t (dec d))) (g ty) (any)))
                  #(list (list 'fn [] (g t))) #(list 'when-let ['w (any)] (any)) #(list 'case (list 'long (g :long)) 0 (g t) '(1 2) (g t) (g t)) #(list 'case (any) :k (g t) nil (g t) '("s" 1) (g t) (g t))
                  #(list 'binding ['*dyn* (g :long)] (g t)) #(list 'locking (list 'quote 'lk) (g t)) #(list 'deref (list 'delay (g t))) #(list 'cond (any) (g t) (any) (g t) :else (g t))
                  #(list 'letfn [(list 'lf ['n] (list 'if (list 'pos? 'n) (list 'lf (list 'dec 'n)) (g t)))] (list 'lf (ri 3))) #(list '.oo 'P (g t)) #(list '-> (g t) 'identity)]
          common (if (= t :any) common (vec (keep-indexed (fn [i f] (when-not (#{9999} i) f)) common)))
          num [#(list (pick '[+ - * max min]) (g t) (g t)) #(list (pick '[inc dec -]) (g t))]
          spec (case t :long (into num [#(list 'long (g :num)) #(list 'count (list 'vector (any) (any))) #(list '.ll 'P (g :long)) #(list 'long (list '.ii 'P (list 'int (g :long)))) #(list 'quot (g :long) (g :long)) '#(do *dyn*) #(list 'bit-and (g :long) (g :long)) #(list '.length (list 'str (any))) #(list 'aget (list 'long-array [(g :long) (g :long)]) (ri 2)) #(list 'alength (list 'object-array [(any)]))])
                      :double (into num [#(list 'double (g :num)) #(list '.dd 'P (g :double)) #(list '/ (g :double) (pick [2.0 0.5 -4.0])) #(list 'Math/abs (g :double)) #(list 'aget (list 'double-array [(g :double)]) 0)])
                      :num (conj num #(g :long) #(g :double))
                      :bool [#(list '= (any) (any)) #(list '< (g :num) (g :num)) #(list '== (g :num) (g :num)) #(list 'nil? (any)) #(list 'not (any)) #(list '.bb 'P (g :bool)) #(list 'instance? 'Long (any)) #(list 'zero? (g :num)) #(list 'identical? (any) nil)]
                      [any any #(list 'vector (any) (any)) #(list 'str (any) (any)) #(list 'and (any) (any)) #(list 'or (any) (any)) #(list 'when (any) (any)) #(hash-map (any) (any)) #(vector (any)) #(list 'throw (list 'ex-info "thrown" {:x (any)})) #(list 'if-let ['w (any)] (any) (any)) #(list 'first (list 'map (list 'fn ['m] (gen (assoc env 'm :any) :any (dec d))) [(any) 3]))])
          fs (if (zero? (ri 2)) common spec) f (pick fs)]
      (if (list? f) '*dyn* (f)))))
;; interpreter
(deftype Recur [vs])
(def macros '#{when-let if-let cond and or when ->})
(declare in)
(defn body [es env] (reduce (fn [_ e] (in e env)) nil es))
(defn truthy [x] (if (or (nil? x) (= false x)) false true))
(defn coerce [s v] (case (:tag (meta s)) long (long v) double (double v) v))
(defn in [f env]
  (cond
    (symbol? f) (cond (contains? env f) (env f) (= f '*dyn*) (:dyn env) (= f 'Long) Long :else @(resolve f))
    (vector? f) (mapv #(in % env) f)
    (map? f) (into {} (map (fn [[k v]] [(in k env) (in v env)]) f))
    (not (seq? f)) f
    :else
    (let [[op & as] f]
      (case (if (symbol? op) op :call)
        if (if (truthy (in (first as) env)) (in (second as) env) (when (= 3 (count as)) (in (nth as 2) env)))
        do (body as env)
        let (body (rest as) (reduce (fn [e [s x]] (assoc e s (in x e))) env (partition 2 (first as))))
        loop (let [ps (partition 2 (first as)) ss (map first ps)] (loop [e (reduce (fn [e [s x]] (assoc e s (in x e))) env ps)] (let [r (body (rest as) e)] (if (instance? Recur r) (recur (into e (map vector ss (.-vs ^Recur r)))) r))))
        recur (Recur. (mapv #(in % env) as))
        try (let [cs (filter #(and (seq? %) (= 'catch (first %))) as) fin (first (filter #(and (seq? %) (= 'finally (first %))) as)) bs (remove #(and (seq? %) (#{'catch 'finally} (first %))) as)]
              (try (try (body bs env) (catch Throwable t (if-let [c (first (filter #(instance? (resolve (second %)) t) cs))] (body (drop 3 c) (assoc env (nth c 2) t)) (throw t)))) (finally (when fin (body (rest fin) env)))))
        fn (let [[ps & bs] as] (fn [& vs] (body bs (into env (map (fn [s v] [s (coerce s v)]) ps vs)))))
        case (let [v (in (first as) env) cl (rest as)] (loop [cl cl] (cond (= 1 (count cl)) (in (first cl) env) (let [c (first cl)] (if (seq? c) (some #(= % v) c) (= c v))) (in (second cl) env) :else (recur (drop 2 cl)))))
        binding (body (rest as) (assoc env :dyn (in (second (first as)) env)))
        quote (first as)
        locking (body (rest as) env)
        delay (delay (body as env))
        letfn (let [[[nm ps & bs]] (first as) e (atom env) h (fn h [& vs] (body bs (into @e (map vector ps vs))))] (reset! e (assoc env nm h)) (body (rest as) @e))
        throw (throw (in (first as) env))
        (when-let if-let) (let [[s x] (first as) v (in x env)] (if (truthy v) (in (second as) (assoc env s v)) (when (= op 'if-let) (in (nth as 2) env))))
        cond (loop [cl as] (when (seq cl) (if (truthy (in (first cl) env)) (in (second cl) env) (recur (drop 2 cl)))))
        and (loop [as as v true] (if (seq as) (let [v (in (first as) env)] (if (truthy v) (recur (rest as) v) v)) v))
        or (loop [as as v nil] (if (seq as) (let [v (in (first as) env)] (if (truthy v) v (recur (rest as) v))) v))
        when (when (truthy (in (first as) env)) (body (rest as) env))
        -> (in (list (second as) (first as)) env)
        .length (.length ^String (in (first as) env)) .oo (in (second as) env) .ll (inc (long (in (second as) env))) .dd (+ 0.5 (double (in (second as) env))) .ii (int (in (second as) env)) .bb (not (.booleanValue ^Boolean (in (second as) env)))
        Math/abs (let [x (in (first as) env)] (if (instance? Long x) (Math/abs (long x)) (Math/abs (double x))))
        / (/ (double (in (first as) env)) (double (in (second as) env)))
        aget (let [a (in (first as) env)] (nth (seq a) (second as))) alength (count (in (first as) env))
        identical? (nil? (in (first as) env))
        (let [h (if (contains? env op) (env op) (if (symbol? op) @(resolve op) (in op env)))] (apply h (mapv #(in % env) as)))))))
(defn outcome [f] (.clear ^java.util.ArrayList (.get logs)) (let [r (try [:ok (let [v (f)] (if (string? v) v (pr-str v)))] (catch clojure.lang.Compiler$CompilerException e [:compiler (str (class (or (ex-cause e) e)) " " (ex-message (or (ex-cause e) e)))]) (catch VerifyError e [:verify (first (.split (str e) "\n"))]) (catch Throwable t [:threw (.getSimpleName (class t))]))] [r (vec (.get logs))]))
(defn size [f] (count (flatten (clojure.walk/postwalk #(if (map? %) (vec %) %) [f]))))
(let [[seed n] *command-line-args* seed (parse-long (or seed "1")) n (parse-long (or n "3000")) bad (atom {}) kinds (atom {})]
  (run! deref (doall (for [th (range 4)] (future (doseq [i (range th n 4)]
    (binding [rnd (java.util.Random. (+ (* 1000003 seed) i)) ids (atom 0)]
    (let [form (gen {} (pick [:any :long :double :bool]) (+ 2 (ri 4)))]
      (when (< (size form) 400)
        (let [a (outcome #(eval form)) b (outcome #(in form {:dyn 5}))]
          (swap! kinds update (first (first a)) (fnil inc 0))
          (when-not (or (= a b) (re-find #"Illegal exception table|needed: boolean" (str (second (first a)))) ; known: CLJ-2521, CLJ-2641
                    (and (= [:threw :threw] [(first (first a)) (first (first b))]) (= (second a) (second b)))) (swap! bad update [(first (first a)) (when (#{:compiler :verify} (first (first a))) (let [m (second (first a))] (subs m 0 (min 90 (count m))))) (first (first b))] (fnil conj []) [form a b])))))))))))
  (println "programs" n "outcomes" @kinds "different" (reduce + (map count (vals @bad))))
  (doseq [[k v] @bad] (println k (count v)) (doseq [[f a b] (take 2 (sort-by (comp size first) v))] (println "   " (binding [*print-meta* true] (pr-str f))) (println "      compiled" a) (println "      model   " b))))
(shutdown-agents)
