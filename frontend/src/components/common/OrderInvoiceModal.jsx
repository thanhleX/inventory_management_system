import React, { useRef } from 'react';
import { Modal, Button, Table, Typography, Divider, Space, Tag } from 'antd';
import { PrinterOutlined, FilePdfOutlined, CheckCircleOutlined } from '@ant-design/icons';
import dayjs from 'dayjs';

const { Title, Text } = Typography;

const OrderInvoiceModal = ({ order, open, onClose }) => {
  const invoiceRef = useRef(null);

  if (!order) return null;

  const handlePrint = () => {
    const printContent = invoiceRef.current;
    if (!printContent) return;

    const printWindow = window.open('', '_blank', 'width=850,height=900');
    if (!printWindow) {
      alert('Vui lòng cho phép mở popup để in hóa đơn');
      return;
    }

    printWindow.document.write(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>Hoa_Don_VietTech_${order.id}</title>
          <meta charset="utf-8" />
          <style>
            @page { size: A4; margin: 15mm; }
            body {
              font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
              color: #222;
              margin: 0;
              padding: 20px;
              line-height: 1.5;
            }
            .header-table { width: 100%; margin-bottom: 24px; border-bottom: 2px solid #1890ff; padding-bottom: 16px; }
            .store-name { font-size: 24px; font-weight: bold; color: #1890ff; }
            .invoice-title { font-size: 22px; font-weight: bold; text-align: center; margin: 20px 0 10px 0; text-transform: uppercase; color: #1f1f1f; }
            .info-box { width: 100%; margin-bottom: 20px; border-collapse: collapse; }
            .info-box td { padding: 6px 8px; vertical-align: top; font-size: 13px; }
            .items-table { width: 100%; border-collapse: collapse; margin-top: 15px; }
            .items-table th, .items-table td { border: 1px solid #ddd; padding: 10px 8px; font-size: 13px; }
            .items-table th { background-color: #f7f9fc; text-align: left; font-weight: 600; }
            .text-right { text-align: right; }
            .text-center { text-align: center; }
            .summary-table { width: 320px; margin-left: auto; margin-top: 20px; border-collapse: collapse; }
            .summary-table td { padding: 6px 8px; font-size: 14px; }
            .total-row { font-size: 16px; font-weight: bold; color: #cf1322; border-top: 2px solid #ddd; }
            .footer-signatures { width: 100%; margin-top: 40px; }
            .footer-signatures td { text-align: center; width: 50%; padding-top: 10px; font-size: 13px; }
            .thanks { text-align: center; font-style: italic; margin-top: 40px; font-size: 13px; color: #666; }
          </style>
        </head>
        <body>
          ${printContent.innerHTML}
          <script>
            window.onload = function() {
              window.print();
              setTimeout(function() { window.close(); }, 500);
            };
          </script>
        </body>
      </html>
    `);
    printWindow.document.close();
  };

  const columns = [
    {
      title: 'STT',
      width: 50,
      align: 'center',
      render: (_, __, index) => index + 1,
    },
    {
      title: 'Tên sản phẩm',
      dataIndex: 'productName',
      key: 'productName',
      render: (name, record) => (
        <div>
          <div style={{ fontWeight: 600 }}>{name}</div>
          {record.variantAttributes && (
            <div style={{ fontSize: 12, color: '#8c8c8c' }}>Phân loại: {record.variantAttributes}</div>
          )}
        </div>
      ),
    },
    {
      title: 'Đơn giá',
      dataIndex: 'price',
      key: 'price',
      align: 'right',
      width: 130,
      render: (price) => `${Number(price || 0).toLocaleString('vi-VN')} đ`,
    },
    {
      title: 'Số lượng',
      dataIndex: 'quantity',
      key: 'quantity',
      align: 'center',
      width: 90,
    },
    {
      title: 'Thành tiền',
      key: 'total',
      align: 'right',
      width: 140,
      render: (_, record) => (
        <span style={{ fontWeight: 600 }}>
          {Number((record.price || 0) * (record.quantity || 1)).toLocaleString('vi-VN')} đ
        </span>
      ),
    },
  ];

  return (
    <Modal
      open={open}
      onCancel={onClose}
      width={780}
      title={
        <Space>
          <FilePdfOutlined style={{ color: '#ff4d4f', fontSize: 20 }} />
          <span>Hóa đơn bán hàng điện tử #{order.id}</span>
        </Space>
      }
      footer={[
        <Button key="close" onClick={onClose}>
          Đóng
        </Button>,
        <Button
          key="print"
          type="primary"
          icon={<PrinterOutlined />}
          onClick={handlePrint}
          style={{ background: '#1890ff', borderRadius: 6 }}
        >
          In / Lưu PDF
        </Button>,
      ]}
    >
      <div
        ref={invoiceRef}
        style={{
          background: '#fff',
          padding: 24,
          borderRadius: 8,
          border: '1px solid #f0f0f0',
        }}
      >
        {/* Header Store */}
        <table style={{ width: '100%', marginBottom: 20, borderBottom: '2px solid #1890ff', paddingBottom: 12 }}>
          <tbody>
            <tr>
              <td style={{ verticalAlign: 'top' }}>
                <div style={{ fontSize: 22, fontWeight: 'bold', color: '#1890ff' }}>VIETTECH STORE</div>
                <div style={{ fontSize: 12, color: '#666', marginTop: 4 }}>
                  Hệ thống bán lẻ máy tính & linh kiện công nghệ cao cấp
                </div>
                <div style={{ fontSize: 12, color: '#666' }}>Địa chỉ: 123 Đường Công Nghệ, Quận 1, TP. Hồ Chí Minh</div>
                <div style={{ fontSize: 12, color: '#666' }}>Hotline: 1900 6868 | Email: hotro@viettech.vn</div>
              </td>
              <td style={{ textAlign: 'right', verticalAlign: 'top' }}>
                <div style={{ fontSize: 14, fontWeight: 'bold', color: '#262626' }}>MÃ ĐƠN HÀNG: #{order.id}</div>
                <div style={{ fontSize: 12, color: '#8c8c8c', marginTop: 4 }}>
                  Ngày tạo: {dayjs(order.createdAt || order.orderDate).format('DD/MM/YYYY HH:mm')}
                </div>
                <div style={{ fontSize: 12, marginTop: 4 }}>
                  Phương thức: <b>{order.paymentMethod?.name || (order.paymentMethodId === 2 ? 'VNPay' : 'COD')}</b>
                </div>
              </td>
            </tr>
          </tbody>
        </table>

        {/* Title */}
        <div style={{ textAlign: 'center', marginBottom: 20 }}>
          <div style={{ fontSize: 20, fontWeight: 'bold', textTransform: 'uppercase', letterSpacing: 1 }}>
            HÓA ĐƠN BÁN HÀNG
          </div>
          <div style={{ fontSize: 12, color: '#8c8c8c', marginTop: 4 }}>
            (Hóa đơn điện tử kiêm phiếu bảo hành VietTech)
          </div>
        </div>

        {/* Customer Information */}
        <div style={{ background: '#fafafa', padding: 12, borderRadius: 6, marginBottom: 20, fontSize: 13 }}>
          <table style={{ width: '100%', borderCollapse: 'collapse' }}>
            <tbody>
              <tr>
                <td style={{ width: '18%', fontWeight: 600, color: '#595959', padding: '4px 0' }}>Khách hàng:</td>
                <td style={{ fontWeight: 600 }}>{order.user?.fullName || order.user?.username || order.shippingAddress?.recipientName || 'Khách hàng'}</td>
                <td style={{ width: '18%', fontWeight: 600, color: '#595959', padding: '4px 0' }}>Số điện thoại:</td>
                <td>{order.shippingAddress?.phone || order.user?.phone || 'Chưa cập nhật'}</td>
              </tr>
              <tr>
                <td style={{ fontWeight: 600, color: '#595959', padding: '4px 0' }}>Địa chỉ nhận:</td>
                <td colSpan={3}>{order.shippingAddress?.fullAddress || order.address?.fullAddress || 'Nhận tại cửa hàng'}</td>
              </tr>
              {order.note && (
                <tr>
                  <td style={{ fontWeight: 600, color: '#595959', padding: '4px 0' }}>Ghi chú:</td>
                  <td colSpan={3} style={{ fontStyle: 'italic' }}>{order.note}</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Products Table */}
        <table className="items-table" style={{ width: '100%', borderCollapse: 'collapse', marginBottom: 20 }}>
          <thead>
            <tr style={{ background: '#f5f5f5' }}>
              <th style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'center', width: 45 }}>STT</th>
              <th style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'left' }}>Tên sản phẩm</th>
              <th style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'right', width: 120 }}>Đơn giá</th>
              <th style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'center', width: 80 }}>Số lượng</th>
              <th style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'right', width: 130 }}>Thành tiền</th>
            </tr>
          </thead>
          <tbody>
            {order.items?.map((item, index) => (
              <tr key={item.id || index}>
                <td style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'center' }}>{index + 1}</td>
                <td style={{ border: '1px solid #e8e8e8', padding: '8px' }}>
                  <div style={{ fontWeight: 600 }}>{item.productName}</div>
                  {item.variantAttributes && (
                    <div style={{ fontSize: 11, color: '#8c8c8c' }}>{item.variantAttributes}</div>
                  )}
                </td>
                <td style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'right' }}>
                  {Number(item.price || 0).toLocaleString('vi-VN')} đ
                </td>
                <td style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'center' }}>
                  {item.quantity}
                </td>
                <td style={{ border: '1px solid #e8e8e8', padding: '8px', textAlign: 'right', fontWeight: 600 }}>
                  {Number((item.price || 0) * (item.quantity || 1)).toLocaleString('vi-VN')} đ
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        {/* Summary Table */}
        <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 24 }}>
          <table style={{ width: 300, borderCollapse: 'collapse', fontSize: 13 }}>
            <tbody>
              <tr>
                <td style={{ padding: '4px 0', color: '#595959' }}>Tạm tính:</td>
                <td style={{ padding: '4px 0', textAlign: 'right', fontWeight: 500 }}>
                  {Number(order.totalAmount || 0).toLocaleString('vi-VN')} đ
                </td>
              </tr>
              {Number(order.discountAmount || 0) > 0 && (
                <tr>
                  <td style={{ padding: '4px 0', color: '#cf1322' }}>Giảm giá (Voucher):</td>
                  <td style={{ padding: '4px 0', textAlign: 'right', color: '#cf1322', fontWeight: 500 }}>
                    -{Number(order.discountAmount || 0).toLocaleString('vi-VN')} đ
                  </td>
                </tr>
              )}
              <tr style={{ borderTop: '2px solid #e8e8e8' }}>
                <td style={{ padding: '8px 0', fontWeight: 'bold', fontSize: 15 }}>Tổng thanh toán:</td>
                <td style={{ padding: '8px 0', textAlign: 'right', fontWeight: 'bold', fontSize: 16, color: '#cf1322' }}>
                  {Number(order.finalAmount || order.totalAmount || 0).toLocaleString('vi-VN')} đ
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        {/* Footer & Signatures */}
        <table style={{ width: '100%', marginTop: 20, textAlign: 'center' }}>
          <tbody>
            <tr>
              <td style={{ width: '50%', verticalAlign: 'top' }}>
                <div style={{ fontWeight: 'bold' }}>Người mua hàng</div>
                <div style={{ fontSize: 12, color: '#8c8c8c' }}>(Ký, ghi rõ họ tên)</div>
                <div style={{ height: 60 }} />
              </td>
              <td style={{ width: '50%', verticalAlign: 'top' }}>
                <div style={{ fontWeight: 'bold' }}>Người bán hàng</div>
                <div style={{ fontSize: 12, color: '#8c8c8c' }}>(Ký, đóng dấu)</div>
                <div style={{ height: 60 }} />
                <div style={{ fontWeight: 600, color: '#1890ff' }}>VietTech Store</div>
              </td>
            </tr>
          </tbody>
        </table>

        <div style={{ textAlign: 'center', marginTop: 24, fontSize: 12, color: '#8c8c8c', fontStyle: 'italic' }}>
          Cảm ơn quý khách đã tin tưởng và đồng hành cùng VietTech Store! Mọi thắc mắc xin vui lòng liên hệ tổng đài 1900 6868.
        </div>
      </div>
    </Modal>
  );
};

export default OrderInvoiceModal;
