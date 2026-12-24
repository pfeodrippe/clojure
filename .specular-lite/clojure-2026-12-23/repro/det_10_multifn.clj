;; bug 10 every time: the hierarchy reference is a thread-bound var; the first thread is held inside its deref, between the check of the
;; cache and the use of the cache (MultiFn.java:142-145), while the second thread fills the cache for its own hierarchy
(println (clojure-version))
(def ^:dynamic *h* (make-hierarchy))
(def held (promise)) (def go (promise)) (def ^:dynamic *hold* nil)
(def h-ref (reify clojure.lang.IRef
             (deref [_] (when (and *hold* (compare-and-set! *hold* :armed :done)) (deliver held true) @go) *h*)
             (setValidator [_ _]) (getValidator [_]) (getWatches [_] {}) (addWatch [this _ _] this) (removeWatch [this _] this)))
(defmulti role identity :hierarchy h-ref)
(defmethod role :admin [_] :admin) (defmethod role :guest [_] :guest)
(let [admin (derive (make-hierarchy) :ann :admin) guest (derive (make-hierarchy) :ann :guest)
      first-thread (future (binding [*h* admin *hold* (atom nil)] (println "ann is :admin here, (role :ann) =" (role :ann))
                             (reset! *hold* :armed) (println "again, while another thread asks:  (role :ann) =" (role :ann))))]
  (deref held 5000 nil)
  (binding [*h* guest] (println "other thread, ann is :guest:       (role :ann) =" (role :ann)))
  (deliver go true) @first-thread)
(shutdown-agents)
