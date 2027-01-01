import sys,runpy,os
sys.path.insert(0,os.path.dirname(__file__)); runpy.run_path(os.path.join(os.path.dirname(__file__),'walk_'+sys.argv[1]+'.py'),run_name='__main__')
