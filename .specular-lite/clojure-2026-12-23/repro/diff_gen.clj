;; random programs with interop, hints, mutable fields, primitive fns, protocols, destructuring: one line per program, to be compared between two Clojure versions
;; diff_gen.clj SEED N > file
(def rnd nil)
(defn ri [n] (long (.nextInt ^java.util.Random rnd (int n))))
(defn pick [v] (nth v (ri (count v))))
(def ids (atom 0))
(defn sy [p] (symbol (str p (swap! ids inc))))
(defprotocol Pr (^long pl [x ^long n]) (pd [x n]) (^String ps [x]))
(defprotocol Pm :extend-via-metadata true (px [x] [x y]))
(definterface Mu (^long getN []) (setN [^long v]) (^double addD [^double d]) (^Object obj [^Object a ^long b]))
(deftype M [^:unsynchronized-mutable ^long n ^:volatile-mutable o ^double d ^String s] Mu (getN [_] n) (setN [_ v] (set! n v)) (addD [_ x] (+ d x)) (obj [_ a b] (set! o [a b]) o) Pr (pl [_ x] (+ n x)) (pd [_ x] [x d]) (ps [_] s))
(defrecord R [a ^long b c] Pr (pl [this x] (+ b x)) (pd [this x] (assoc this :a x)) (ps [_] (str a)))
(extend-type String Pr (pl [s x] (+ (count s) x)) (pd [s x] [s x]) (ps [s] s) Pm (px ([x] [:s x]) ([x y] [x y])))
(extend-type Long Pr (pl [s x] (+ s x)) (pd [s x] (* s x)) (ps [s] (str s)) Pm (px ([x] x) ([x y] (+ x (count (str y))))))
(extend-type nil Pm (px ([x] :nil) ([x y] y)))
(defn ^long pf1 [^long a] (inc a))
(defn pf2 ^long [^long a ^double b] (+ a (long b)))
(defn pf3 ^double [^double b a] (if (string? a) (* b 2) b))
(defn vf ([] 0) ([a] [a]) ([a b] [a b]) ([a b & r] [a b r]))
(defn kf [& {:keys [a b] :or {b 7} :as m}] [a b m])
(defmacro hm [x] `(let [y# ~x] y#))
(defmacro hs [x] (with-meta `(str ~x) {:tag 'String}))
(defmacro cnt [& f] (count f))
(defmulti mf (fn [x & _] (class x)))
(defmethod mf Long [x & r] [:long x r]) (defmethod mf String [x & r] [:str x]) (defmethod mf :default [x & r] [:def (class x)])
(def ^:const K 42) (def ^:dynamic *d* 1) (def ^long hv 5) (def ^String hsv "hsv")
(declare g)
(defn ls [env t] (vec (for [[s ty] env :when (or (= t :any) (= t ty))] s)))
(defn leaf [env t] (let [l (ls env t)] (if (and (seq l) (pos? (ri 3))) (pick l) (case t :long (pick [0 1 2 -1 7 'K 'hv '*d*]) :double (pick [0.5 1.0 -2.5 3.0]) :str (pick ["" "abc" "x1" 'hsv]) :bool (pick [true false]) :rec (pick ['(->R 1 2 3) '(map->R {:b 1 :z 2})]) :mu '(->M 1 :o 0.5 "ms") (pick [nil :k 1 "s" 2.5 \c 'K [1 2] {:a 1} #{1}])))))
(defn g [env t d]
  (if (<= d 0) (leaf env t)
    (let [e (fn ([ty] (g env ty (dec d))) ([en ty] (g en ty (dec d)))) an #(e (pick [:any :long :double :str :bool :rec :mu]))
          common
          [#(let [s (sy "l") ty (pick [:long :double :str :any :rec :mu])] (list 'let [(if (and (#{:str} ty) (zero? (ri 2))) (with-meta s {:tag 'String}) s) (e ty)] (g (assoc env s ty) t (dec d))))
           #(list 'if (e :bool) (e t) (e t)) #(list 'do (an) (e t)) #(list 'try (e t) (list 'catch 'Exception 'ex (e t))) #(list 'try (e t) (list 'finally (an))) #(list 'hm (e t)) #(list 'identity (e t))
           #(let [i (sy "i") a (sy "a")] (list 'loop [i 0 a (e t)] (list 'if (list '< i (inc (ri 3))) (list 'recur (list (pick '[inc unchecked-inc]) i) (g (assoc env i :long a t) t (dec d))) a)))
           #(let [s (sy "f") a (sy "p")] (list 'let [s (list 'fn [(with-meta a {:tag 'long})] (g (assoc env a :long) t (dec d)))] (list s (e :long))))
           #(let [s (sy "f") a (sy "p")] (list 'let [s (list 'fn (with-meta [(with-meta a {:tag 'double}) 'o] {:tag 'long}) (g (assoc env a :double 'o :any) :long (dec d)))] (list 'do (list s (e :double) (an)) (e t))))
           #(let [a (sy "k") b (sy "k")] (list 'let [{:keys [a] b :b :or {a 1}} (pick [{:b 2} (e :rec) (e :any) nil])] (g (assoc env a :any b :any) t (dec d))))
           #(let [a (sy "v") b (sy "v")] (list 'let [[a '& b] (pick [[1 2 3] "ab" nil (list 'list (an) (an))])] (g (assoc env a :any b :any) t (dec d))))
           #(list 'binding ['*d* (e :any)] (e t)) #(list 'case (pick [(e :long) (e :any) (e :str)]) 0 (e t) 1 (e t) "abc" (e t) :k (e t) (e t)) #(list 'letfn [(list 'z ['n] (list 'if (list 'pos? 'n) (list 'z (list 'dec 'n)) (e t)))] (list 'z 2))
           #(let [m (sy "m")] (list 'let [m (e :mu)] (list '.setN m (e :long)) (g (assoc env m :mu) t (dec d)))) #(list 'when-let ['w (e t)] (e t)) #(list 'cond (e :bool) (e t) :else (e t)) #(list 'deref (list 'delay (e t))) #(list 'first (list 'mapv (list 'fn ['q] (g (assoc env 'q :any) t (dec d))) [(an)]))
           #(list 'doto (e t) (list 'str (an))) #(list 'locking (list 'quote 'x) (e t)) #(list 'do (list 'def (sy "gl") (an)) (e t)) #(list '-> (e t) 'hm)]
          own (case t
                :long [#(list (pick '[+ - * max min quot rem bit-and bit-xor unchecked-add unchecked-multiply]) (e :long) (e :long)) #(list '.getN (e :mu)) #(list 'pl (e (pick [:mu :rec :str :long])) (e :long)) #(list 'pf1 (e :long)) #(list 'pf2 (e :long) (e :double)) #(list '.length (e :str)) #(list 'count (e :str)) #(list 'long (e (pick [:double :long :any]))) #(list '.b (with-meta (e :rec) nil)) #(list 'cnt (an) (an)) #(list 'Long/parseLong (list 'str (e :long))) #(list '.indexOf (e :str) (e :str)) #(list 'aget (list 'long-array [(e :long) 5]) 0) #(list 'let ['ar (list 'long-array 3)] (list 'aset 'ar 1 (e :long)) (list '+ (list 'aget 'ar 1) (e :long))) #(list 'Math/abs (e :long)) #(list 'int (e :long)) #(list 'alength (list 'into-array 'Object [(an)])) #(list '.compareTo (e :str) (e :str)) #(list 'hash (e :str)) #(list 'pf1 (e :any)) #(list 'inc (e :any)) #(list '. (e :mu) 'getN)]
                :double [#(list (pick '[+ - * max]) (e :double) (e (pick [:double :long]))) #(list '.addD (e :mu) (e :double)) #(list 'pf3 (e :double) (an)) #(list 'Math/sqrt (e :double)) #(list 'double (e (pick [:long :any :double]))) #(list '.d (e :mu)) #(list 'Double/parseDouble (list 'str (e :double))) #(list '.-d (e :mu)) #(list 'Math/max (e :double) (e :double)) #(list '* 1.5 (e :any))]
                :str [#(list 'str (an) (an)) #(list '.toUpperCase (e :str)) #(list 'ps (e (pick [:mu :rec :str :long]))) #(list 'hs (e :any)) #(list '.concat (e :str) (e :str)) #(list '.-s (e :mu)) #(list 'subs (e :str) 0) #(list 'String/valueOf (e (pick [:long :double :bool]))) #(list 'name (e :any)) #(list 'String/.trim (e :str)) #(list '.substring (e :str) (e :long)) #(list 'String/format "%s-%s" (list 'into-array 'Object [(an) (an)])) #(list '.toString (e :any)) #(list '.replace (e :str) \a \b)]
                :bool [#(list '= (an) (an)) #(list (pick '[< > <= ==]) (e :long) (e (pick [:long :double]))) #(list '.isEmpty (e :str)) #(list '.equals (e :str) (an)) #(list 'instance? (pick '[String Long R Number]) (an)) #(list 'nil? (an)) #(list 'zero? (e :long)) #(list 'satisfies? 'Pr (an)) #(list '.startsWith (e :str) (e :str)) #(list 'not (e :bool)) #(list 'and (e :bool) (e :bool)) #(list 'contains? (e :any) (e :any)) #(list 'identical? (e :any) (e :any)) #(list 'Boolean/parseBoolean (e :str))]
                :rec [#(list 'assoc (e :rec) (pick [:a :c :zz]) (an)) #(list '->R (an) (e :long) (an)) #(list 'pd (e :rec) (an)) #(list 'with-meta (e :rec) {:m 1}) #(list 'R. (an) (e :long) (an)) #(list 'merge (e :rec) {:a (an)})]
                :mu [#(list '->M (e :long) (an) (e :double) (e :str)) #(list 'M. (e :long) (an) (e :double) (e :str))]
                [an an #(list 'vector (an) (an)) #(list 'vf (an) (an) (an)) #(list 'apply 'vf (an) [(an) (an)]) #(list 'kf :a (an)) #(list 'kf {:a (an) :c 1}) #(list :a (e :rec)) #(list :b (e :any) (an)) #(list 'mf (an)) #(list 'mf (an) (an)) #(list 'px (e :any)) #(list 'px (e :any) (an)) #(list 'pd (e (pick [:mu :rec :str :long])) (an)) #(list '.obj (e :mu) (an) (e :long)) #(list '.a (e :rec)) #(list 'class (an)) #(hash-map :a (an) (an) 2) #(vector (an) (an)) #(list 'set! '*d* (an)) #(list 'reduce '+ (e :long) [(e :long) (e :double)])
                 #(list 'px (list 'reify 'Pm (list 'px ['this] (e :any)))) #(list 'pl (list 'reify 'Pr (list 'pl ['_ 'x] (list '+ 'x (g (assoc env 'x :long) :long (dec d))))) (e :long)) #(list '.apply (list 'reify 'java.util.function.Function (list 'apply ['_ 'x] (an))) (an)) #(list 'throw (list 'ex-info "t" {:x (an)})) #(list 'eval (list 'quote (e {} :any))) #(list 'list (list 'quote (list 'a (an)))) #(list 'or (e :bool) (an)) #(list '.toString (an)) #(list 'if-some ['w (an)] (an) (an)) #(list 'map 'inc [(e :long)]) #(list 'some-> (an) 'str) #(list 'mapv 'String/.length [(e :str)]) #(list 'mapv 'Long/parseLong [(list 'str (e :long))]) #(list 'comp 'inc) #(list 'java.util.Collections/sort (list 'java.util.ArrayList. [(e :long) 1]) (list 'fn ['a 'b] (list 'compare 'a 'b)))])
          f (pick (if (pos? (ri 3)) own common))]
      (f))))
(defn show [x] (cond (nil? x) "nil" (instance? M x) "M" (fn? x) "fn" (class? x) (str x) (map? x) (str (.getSimpleName (class x)) (into (sorted-map-by #(compare (str %1) (str %2))) (map (fn [[k v]] [(show k) (show v)]) x))) (vector? x) (mapv show x) (seq? x) (apply list "seq" (map show x)) (set? x) (sort (map show x)) :else (str (.getSimpleName (class x)) " " (pr-str x))))
(defn clean [s] (-> (str s) (.replaceAll "@[0-9a-f]+|0x[0-9a-f]+|__\\d+|eval\\d+|\\$fn|\\(.*?\\.clj:\\d+:\\d+\\)|nest\\d+" "") (.replaceAll "is in unnamed module.*|is in module.*|are in .*" "")))
(let [[seed n] *command-line-args* seed (parse-long (or seed "1")) n (parse-long (or n "1000"))]
  (dotimes [i n]
    (alter-var-root #'rnd (constantly (java.util.Random. (+ (* 7000003 seed) i)))) (reset! ids 0)
    (let [form (g {} (pick [:any :long :double :str :bool :rec]) (+ 2 (ri 4)))]
      (println i (clean (try (show (binding [*d* 1] (eval form))) (catch clojure.lang.Compiler$CompilerException e (let [c (or (ex-cause e) e)] (str "COMPILE " (.getSimpleName (class c)) " " (ex-message c)))) (catch Throwable t (str "THROW " (.getSimpleName (class t)) " " (ex-message t)))))
               (when (System/getProperty "forms") (str " <= " (binding [*print-meta* false] (pr-str form)))))))
  (flush))
(System/exit 0)
