;; compiled code with locking, try/catch/finally, loop/recur, closures, throw, mutable fields and early exits: the trace of effects against an interpreter, and every monitor must be free afterwards
;; lock_model.clj SEED N
(println (clojure-version))
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(def ^:dynamic *log* nil)
(def locks [(Object.) (Object.) (Object.)])
(defn held [] (mapv #(Thread/holdsLock %) locks))
(defn t! [x] (swap! *log* conj [x (held)]) x)
(definterface Cell (g []) (^Object s [v]))
(deftype MCell [^:unsynchronized-mutable v ^:volatile-mutable ^long w] Cell (g [_] [v w]) (s [this x] (locking this (try (set! v x) (set! w (inc w)) (when (= 0 (mod w 3)) (throw (IllegalStateException. "cell"))) v (finally (set! w (inc w)))))))
;; programs as data; d = depth
(defn gen [d]
  (if (zero? d) (#(% (ri 4)) [[:t (ri 9)] [:const (ri 9)] [:throw (ri 3)] [:nil]])
    (case (int (ri 11)) (0 1) [:lock (ri 3) (gen (dec d)) (gen (dec d))] (2 3) [:try (gen (dec d)) (ri 3) (gen (dec d)) (gen (dec d))] 4 [:do (gen (dec d)) (gen (dec d))]
      5 [:loop (inc (ri 3)) (gen (dec d))] 6 [:fn (gen (dec d))] 7 [:if (gen (dec d)) (gen (dec d)) (gen (dec d))] 8 [:let (gen (dec d)) (gen (dec d))] 9 [:lockloop (ri 3) (inc (ri 3)) (gen (dec d))] 10 [:t (ri 9)])))
(def exs [IllegalStateException ArithmeticException clojure.lang.ExceptionInfo])
(defn mk [i] (case (int i) 0 (IllegalStateException. "a") 1 (ArithmeticException. "b") 2 (ex-info "c" {})))
(defn code [[op a b c d :as p]]
  (case op :t `(t! ~a) :const a :nil nil :throw `(throw (mk ~a)) :lock `(locking (locks ~a) ~(code b) ~(code c)) :do `(do ~(code a) ~(code b))
    :try `(try ~(code a) (catch ~(symbol (.getName ^Class (exs b))) ~'e (t! :caught) ~(code c)) (finally (t! :fin) ~(code d)))
    :loop `(loop [i# 0 r# nil] (if (< i# ~a) (recur (inc i#) (vector (t! i#) ~(code b))) r#)) :fn `((fn [] ~(code a))) :if `(if ~(code a) ~(code b) ~(code c)) :let `(let [x# ~(code a) y# ~(code b)] [x# y#])
    :lockloop `(loop [i# 0] (let [r# (locking (locks ~a) (t! :in) ~(code c))] (if (< (inc i#) ~b) (recur (inc i#)) r#)))))
(declare ev)
(defn ev [[op a b c d]]
  (case op :t (t! a) :const a :nil nil :throw (throw (mk a)) :lock (locking (locks a) (ev b) (ev c)) :do (do (ev a) (ev b))
    :try (let [r (try [:ok (ev a)] (catch Throwable t [:ex t])) r2 (if (and (= :ex (r 0)) (instance? (exs b) (r 1))) (try (t! :caught) [:ok (ev c)] (catch Throwable t [:ex t])) r)] (t! :fin) (ev d) (if (= :ok (r2 0)) (r2 1) (throw (r2 1))))
    :loop (reduce (fn [_ i] [(t! i) (ev b)]) nil (range a)) :fn (ev a) :if (if (ev a) (ev b) (ev c)) :let [(ev a) (ev b)]
    :lockloop (reduce (fn [_ _] (locking (locks a) (t! :in) (ev c))) nil (range b))))
(defn go [f] (binding [*log* (atom [])] (let [r (try [:ok (f)] (catch Throwable t [:ex (class t) (ex-message t)]))] [r @*log* (held)])))
(let [n (parse-long (or (second *command-line-args*) "8000")) bad (atom nil) c (atom 0)]
  (dotimes [_ n] (let [p (gen 4) f (try (eval `(fn [] ~(code p))) (catch Throwable t (fn [] [:compile (ex-message (or (ex-cause t) t))]))) x (go f) y (go #(ev p))]
     (when (or (not= x y) (some true? (x 2))) (swap! c inc) (when (or (nil? @bad) (< (count (pr-str p)) (count (pr-str (first @bad))))) (reset! bad [p x y])))))
  (println n "programs; different:" @c) (when @bad (prn (code (first @bad))) (prn (rest @bad)))
  (let [x (MCell. 0 0)] (println "cell" (vec (repeatedly 6 #(try (.s x 5) (catch IllegalStateException _ :ex)))) (.g x) (Thread/holdsLock x))))
