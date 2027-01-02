"""Runs a command on a private Windows desktop, so no window ever shows. hidden.py LOG SECONDS COMMAND"""
import sys, win32service, win32process, win32event, win32file, win32security, win32con, win32job
log, seconds, command = sys.argv[1], int(sys.argv[2]), sys.argv[3]
name = 'blueprint-test'
desk = win32service.CreateDesktop(name, 0, win32con.GENERIC_ALL, None)
sa = win32security.SECURITY_ATTRIBUTES(); sa.bInheritHandle = True
out = win32file.CreateFile(log, win32con.GENERIC_WRITE, win32con.FILE_SHARE_READ, sa, win32con.CREATE_ALWAYS, 0, None)
si = win32process.STARTUPINFO(); si.lpDesktop = name; si.dwFlags = win32con.STARTF_USESTDHANDLES; si.hStdOutput = out; si.hStdError = out
job = win32job.CreateJobObject(None, '')
info = win32job.QueryInformationJobObject(job, win32job.JobObjectExtendedLimitInformation)
info['BasicLimitInformation']['LimitFlags'] = win32job.JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
win32job.SetInformationJobObject(job, win32job.JobObjectExtendedLimitInformation, info)
p, t, _, _ = win32process.CreateProcess(None, command, None, None, True, win32process.BELOW_NORMAL_PRIORITY_CLASS | win32con.CREATE_SUSPENDED | win32con.CREATE_NO_WINDOW, None, None, si)
win32job.AssignProcessToJobObject(job, p); win32process.ResumeThread(t)
if win32event.WaitForSingleObject(p, seconds * 1000): sys.exit('timed out')
sys.exit(win32process.GetExitCodeProcess(p))
