;; hierarchies, multimethods and protocols against plain models, with changes between the calls.  dispatch_model.clj SEED ROUNDS
(println (clojure-version))
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(def rounds (parse-long (or (second *command-line-args*) "3000")))
(def bad (atom {})) (def n (atom 0))
(defn chk [k info got want] (swap! n inc) (when (not= got want) (swap! bad update k (fn [[c b]] [(inc (or c 0)) (if (or (nil? b) (< (count (pr-str info)) (count (pr-str (b 0))))) [info :got got :want want] b)]))))
;; 1. derive/underive against a graph: edges = set of [child parent]
(defn up [es x] (loop [s #{} q [x]] (if-let [[y & m] (seq q)] (let [ps (remove s (for [[c p] es :when (= c y)] p))] (recur (into s ps) (into (vec m) ps))) s)))
(def ks (mapv #(keyword "k" (str %)) (range 7)))
(dotimes [_ rounds]
  (loop [h (make-hierarchy) es #{} i 0 log []]
    (when (< i 14)
      (let [a (ks (ri 7)) b (ks (ri 7)) add (< (ri 10) 7) log (conj log [(if add 'derive 'underive) a b])
            ok (and (not= a b) (or (es [a b]) (and (not (contains? (up es b) a)) (not (contains? (up es a) b)))))
            h2 (try (if add (derive h a b) (underive h a b)) (catch Throwable t (if (or (instance? AssertionError t) (instance? Exception t)) :ex)))
            es2 (cond add (if ok (conj es [a b]) es) (= h2 :ex) es :else (disj es [a b]))]
        (when add (chk :derive-throws log (= h2 :ex) (not ok)))
        (let [h (if (= h2 :ex) h h2)]
          (doseq [k ks] (chk :parents [log k] (set (parents h k)) (set (for [[c p] es2 :when (= c k)] p))) (chk :ancestors [log k] (set (ancestors h k)) (up es2 k)) (chk :descendants [log k] (set (descendants h k)) (set (filter #(contains? (up es2 %) k) ks))))
          (recur h es2 (inc i) log))))))
;; 2. multimethods on keywords with preferences: the method that dominates all other applicable ones, else an exception (known, bug 44: it may throw although there is one, or take one although a preference is missing)
(def H (atom nil))
(dotimes [_ rounds]
  (let [h (atom (make-hierarchy)) m (clojure.lang.MultiFn. "m" identity :default h) es (atom #{}) ms (atom {}) pf (atom #{}) log (atom [])
        prefers*? (fn pr [x y] (or (@pf [x y]) (some #(pr x %) (for [[c p] @es :when (= c y)] p)) (some #(pr % y) (for [[c p] @es :when (= c x)] p))))
        isa*? (fn [x y] (or (= x y) (contains? (up @es x) y))) dom (fn [x y] (or (prefers*? x y) (isa*? x y)))]
    (dotimes [i 25]
      (let [a (ks (ri 7)) b (ks (ri 7))]
        (case (int (ri 9))
          (0 1) (when (try (swap! h derive a b) true (catch Throwable _ false)) (swap! es conj [a b]) (swap! log conj [:derive a b]))
          (2 3) (do (.addMethod m a (constantly [a i])) (swap! ms assoc a [a i]) (swap! log conj [:method a i]))
          4 (when (try (.preferMethod m a b) true (catch Throwable _ false)) (swap! pf conj [a b]) (swap! log conj [:prefer a b]))
          5 (do (.removeMethod m a) (swap! ms dissoc a) (swap! log conj [:remove a]))
          6 (when (try (swap! h underive a b) true (catch Exception _ false)) (swap! es disj [a b]) (swap! log conj [:underive a b])) ; may throw: bug 46
          (doseq [k (if (zero? (ri 3)) ks [a])]
            (let [app (filter #(isa*? k %) (keys @ms)) best (filter (fn [x] (every? #(dom x %) app)) app) got (try (m k) (catch IllegalArgumentException t (if (re-find #"neither" (ex-message t)) :conflict :none)))
                  want (cond (empty? app) (get @ms :default :none) (= 1 (count best)) (@ms (first best)) (empty? best) :conflict :else :many)]
              (cond (= want :many) nil (or (= got :conflict) (= want :conflict)) (chk :bug44 0 1 1) :else (chk :dispatch [@log k] got want)))))))))
;; 3. protocols: class chain and nil, Object; extends between calls, through one call site, apply, and satisfies?
(definterface I1) (definterface I2)
(defn site [f] (eval `(fn [x#] (~f x#))))
(dotimes [r (quot rounds 30)]
  (let [p (symbol (str "P" r)) f (symbol (str "pf" r)) _ (eval `(defprotocol ~p (~f [x#]))) pv @(resolve p) s (site f) t (atom {}) log (atom [])
        objs {Long 1 Integer (int 1) String "a" java.util.ArrayList (java.util.ArrayList.) java.util.LinkedHashMap (java.util.LinkedHashMap.) nil nil Double 1.5 java.util.HashMap (java.util.HashMap.)}
        cls [Long Integer Number String Object nil java.util.ArrayList java.util.AbstractList java.util.HashMap java.util.AbstractMap java.util.LinkedHashMap]]
    (dotimes [i 25]
      (if (zero? (ri 3)) (let [c (rand-nth cls)] (extend c pv {(keyword f) (constantly [c i])}) (swap! t assoc c [c i]) (swap! log conj [c i]))
        (let [[c o] (rand-nth (seq objs)) want (if (nil? c) (get @t nil :none) (or (some @t (take-while some? (iterate #(.getSuperclass ^Class %) c))) :none)) run (fn [g] (try (g o) (catch IllegalArgumentException _ :none)))]
          (chk :protocol-site [@log c] (run s) want) (chk :protocol-var [@log c] (run @(resolve f)) want) (chk :satisfies [@log c] (boolean (satisfies? @(resolve p) o)) (not= want :none)))))))
(println @n "checks; different:" (or (seq @bad) "none"))
