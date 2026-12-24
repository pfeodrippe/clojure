;; dynamic bindings against a pure model: bound-fn pushes the captured bindings on top of the caller's; random nests of binding, set!, bound-fn, future, send, pmap, lazy seqs, with-redefs-free
;; binding_model.clj SEED SECONDS
(println (clojure-version))
(def ^:dynamic *a* 0) (def ^:dynamic *b* 0) (def ^:dynamic *c* 0)
(def vs [#'*a* #'*b* #'*c*])
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
;; program = list of ops; run returns the vector of everything read. env in the model: {:root [..] :frame nil | {i -> atom}}; a frame's cells are shared by conveyed frames (set! only allowed by the owner thread)
(defn gen [d] (vec (repeatedly (inc (ri 3)) #(case (if (zero? d) (ri 3) (ri 13))
   0 [:read (ri 3)] 1 [:set (ri 3) (ri 100)] 2 [:read-all]
   3 [:binding (vec (distinct (repeatedly (inc (ri 2)) (fn [] (ri 3))))) (ri 100) (gen (dec d))]
   4 [:future (gen (dec d))] 5 [:bound-fn (gen (dec d)) (ri 3) (ri 100)] 6 [:agent (gen (dec d))] 7 [:pmap (gen (dec d))]
   8 [:thread (gen (dec d))] 9 [:with-bindings (ri 3) (ri 100) (gen (dec d))] 10 [:throwing (ri 3) (ri 100) (gen (dec d))] 11 [:bound-fn* (gen (dec d)) (ri 3) (ri 100)] 12 [:delay (ri 3) (ri 100) (gen (dec d))]))))
(declare run)
(defn run1 [op]
  (case (op 0)
    :read [@(vs (op 1))] :read-all (mapv deref vs)
    :set [(try (var-set (vs (op 1)) (op 2)) (catch IllegalStateException _ :ise))]
    :binding (with-bindings (into {} (map-indexed (fn [k i] [(vs i) (+ k (op 2))]) (op 1))) (run (op 3)))
    :with-bindings (with-bindings* {(vs (op 1)) (op 2)} run (op 3))
    :future @(future (run (op 1)))
    :bound-fn (let [f (bound-fn [] (run (op 1)))] (with-bindings {(vs (op 2)) (op 3)} (f)))
    :bound-fn* (let [f (bound-fn* #(run (op 1))) p (promise)] (.start (Thread. (fn [] (deliver p (with-bindings {(vs (op 2)) (op 3)} (f)))))) @p)
    :agent (let [a (agent nil) p (promise)] (send-off a (fn [_] (deliver p (try (run (op 1)) (catch Throwable t t))))) (release-pending-sends) @p)
    :pmap (vec (apply concat (pmap (fn [_] (run (op 1))) [1 2 3])))
    :thread (let [p (promise)] (.start (Thread. #(deliver p (try (run (op 1)) (catch Throwable t t))))) @p)
    :throwing (let [r (atom nil)] (try (with-bindings {(vs (op 1)) (op 2)} (reset! r (run (op 3))) (throw (ex-info "x" {}))) (catch clojure.lang.ExceptionInfo _)) @r)
    :delay (let [d (with-bindings {(vs (op 1)) (op 2)} (delay (run (op 3))))] @d)))
(defn run [p] (into [] (mapcat run1) p))
;; model: frame = {i [owner atom]}; tid = thread id
(def ids (atom 0))
(defn mrun [p frame tid]
  (let [bind (fn [fr m t] (reduce-kv (fn [f i v] (assoc f i [t (atom v)])) fr m))
        rd (fn [fr i] (if-let [[_ c] (fr i)] @c 0))]
    (into [] (mapcat (fn [op]
      (case (op 0)
        :read [(rd frame (op 1))] :read-all (mapv #(rd frame %) [0 1 2])
        :set [(if-let [[o c] (frame (op 1))] (if (= o tid) (reset! c (op 2)) :ise) :ise)]
        :binding (mrun (op 3) (bind frame (into {} (map-indexed (fn [k i] [i (+ k (op 2))]) (op 1))) tid) tid)
        (:with-bindings :throwing) (mrun (op 3) (bind frame {(op 1) (op 2)} tid) tid)
        :delay (mrun (op 3) frame tid)
        (:future :agent) (mrun (op 1) frame (swap! ids inc))
        :bound-fn (mrun (op 1) (bind (bind frame {(op 2) (op 3)} tid) (into {} (map (fn [[i [_ c]]] [i @c]) frame)) tid) tid)
        :bound-fn* (let [t (swap! ids inc)] (mrun (op 1) (bind (bind {} {(op 2) (op 3)} t) (into {} (map (fn [[i [_ c]]] [i @c]) frame)) t) t))
        :pmap (vec (mapcat (fn [_] (mrun (op 1) frame (swap! ids inc))) [1 2 3]))
        :thread (mrun (op 1) {} (swap! ids inc))))) p)))
(let [end (+ (System/currentTimeMillis) (* 1000 (parse-long (or (second *command-line-args*) "20")))) n (atom 0) bad (atom {})]
  (while (< (System/currentTimeMillis) end)
    (let [p (gen 3) f (future (run p)) r (try (deref f 5000 :HANG) (catch Throwable t (str t))) m (mrun p {} 0)]
      (swap! n inc)
      (when (not= r m) (swap! bad update :all (fn [[c b]] [(inc (or c 0)) (if (or (nil? b) (< (count (pr-str p)) (count (pr-str (first b))))) [p r m] b)])))))
  (println @n "programs; different from the model:" @bad))
(System/exit 0)
