import sys,cv2,numpy as np
def sheet(ims,cols,w,h,out):
    rows=[]
    ims=[cv2.resize(i,(w,h),interpolation=cv2.INTER_AREA) for i in ims]
    while len(ims)%cols: ims.append(np.zeros((h,w,3),np.uint8))
    cv2.imwrite(out,np.vstack([np.hstack(ims[r:r+cols]) for r in range(0,len(ims),cols)]))
if __name__=='__main__':
    sheet([cv2.imread(f) for f in sys.argv[5:]],int(sys.argv[2]),int(sys.argv[3]),int(sys.argv[4]),sys.argv[1])
